package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.TypeDocument;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.services.IdentiteService;
import ci.tmk.partenaire.application.services.OperationYangoService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validation humaine d'un dossier (section 6.2, étape 3) : pièces obligatoires présentes, nouveau contrôle de
 * doublon contre le parc, puis planification de la création du profil Yango (étape 4).
 */
public class ValiderInscriptionUseCase {

    private final InscriptionRepository inscriptions;
    private final ChauffeurRepository chauffeurs;
    private final IdentiteService identites;
    private final OperationYangoService operations;
    private final AuditRepository audit;
    private final Clock horloge;

    public ValiderInscriptionUseCase(InscriptionRepository inscriptions, ChauffeurRepository chauffeurs,
                                     IdentiteService identites, OperationYangoService operations,
                                     AuditRepository audit, Clock horloge) {
        this.inscriptions = inscriptions;
        this.chauffeurs = chauffeurs;
        this.identites = identites;
        this.operations = operations;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional
    public InscriptionProspect valider(UUID id, String par) {
        InscriptionProspect inscription = verrouiller(id);
        inscription.statut().verifierTransition(StatutInscription.VALIDEE);
        Set<TypeDocument> presents = inscription.documents().stream().map(DocumentInscription::type)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(TypeDocument.class)));
        // Dossier saisi par la gestion (sans prospecteur) : l'original a été vu, la photo du permis est facultative.
        if (inscription.prospecteurId() != null && !presents.containsAll(TypeDocument.OBLIGATOIRES)) {
            Set<TypeDocument> manquants = EnumSet.copyOf(TypeDocument.OBLIGATOIRES);
            manquants.removeAll(presents);
            throw new ExceptionMetier("DOCUMENTS_MANQUANTS", "Pièces manquantes : " + manquants);
        }
        // Le parc a pu être synchronisé depuis la saisie : nouveau contrôle avant de créer quoi que ce soit chez Yango.
        IdentiteDechiffree identite = identites.devoiler(inscriptions.identite(id).orElseThrow());
        if (chauffeurs.findByTelephoneOuPermis(identite.telephone(), identite.numeroPermis()).isPresent()) {
            inscriptions.mettreAJour(id, Map.of("statut", StatutInscription.REJETEE_DOUBLON.name(), "traitee_par", par,
                    "traitee_le", horloge.instant(), "motif", "Chauffeur déjà présent dans le parc"));
            audit.tracer(par, "INSCRIPTION_DOUBLON", "inscription:" + id, null, Map.of());
            return inscriptions.findById(id).orElseThrow();
        }
        UUID operation = operations.planifierCreationProfil(id, par);
        StatutInscription.VALIDEE.verifierTransition(StatutInscription.CREATION_EN_COURS);
        inscriptions.mettreAJour(id, Map.of("statut", StatutInscription.CREATION_EN_COURS.name(), "traitee_par", par,
                "traitee_le", horloge.instant(), "operation_yango_id", operation));
        audit.tracer(par, "INSCRIPTION_VALIDEE", "inscription:" + id, null, Map.of("operationYango", operation));
        return inscriptions.findById(id).orElseThrow();
    }

    @Transactional
    public InscriptionProspect rejeter(UUID id, String motif, String par) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif du rejet est obligatoire");
        }
        InscriptionProspect inscription = verrouiller(id);
        inscription.statut().verifierTransition(StatutInscription.REJETEE);
        inscriptions.mettreAJour(id, Map.of("statut", StatutInscription.REJETEE.name(), "traitee_par", par,
                "traitee_le", horloge.instant(), "motif", motif));
        audit.tracer(par, "INSCRIPTION_REJETEE", "inscription:" + id, null, Map.of("motif", motif));
        return inscriptions.findById(id).orElseThrow();
    }

    private InscriptionProspect verrouiller(UUID id) {
        return inscriptions.findByIdPourMiseAJour(id).orElseThrow(() -> new RessourceIntrouvableException("Inscription", id));
    }
}
