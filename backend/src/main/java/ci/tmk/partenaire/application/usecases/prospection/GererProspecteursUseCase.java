package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.services.IdentiteService;
import org.springframework.transaction.annotation.Transactional;

/** Fiches prospecteurs (le compte de connexion est créé dans Keycloak avec le même téléphone). */
public class GererProspecteursUseCase {

    private final ProspecteurRepository prospecteurs;
    private final AuditRepository audit;
    private final Clock horloge;

    public GererProspecteursUseCase(ProspecteurRepository prospecteurs, AuditRepository audit, Clock horloge) {
        this.prospecteurs = prospecteurs;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional
    public Prospecteur creer(String nom, String telephone, String type, UUID superviseurId, String par) {
        return creer(nom, telephone, type, superviseurId, false, par);
    }

    /** Crée la fiche ; [creationDirecte] : chauffeurs et véhicules sans validation dès le départ (ADR 0025). Tracé. */
    @Transactional
    public Prospecteur creer(String nom, String telephone, String type, UUID superviseurId, boolean creationDirecte,
                             String par) {
        if (nom == null || nom.isBlank()) {
            throw new ExceptionMetier("NOM_OBLIGATOIRE", "Le nom du prospecteur est obligatoire");
        }
        String tel = IdentiteService.telephoneValide(telephone);
        if (prospecteurs.findByTelephone(tel).isPresent()) {
            throw new ExceptionMetier("PROSPECTEUR_EXISTANT", "Un prospecteur utilise déjà ce numéro");
        }
        Prospecteur prospecteur = new Prospecteur(UUID.randomUUID(), nom.trim(), tel, superviseurId, "ACTIF",
                type == null ? "INDEPENDANT" : type, horloge.instant(), creationDirecte);
        prospecteurs.inserer(prospecteur);
        audit.tracer(par, "PROSPECTEUR_CREE", "prospecteur:" + prospecteur.id(), null,
                Map.of("telephone", tel, "creationDirecte", creationDirecte));
        return prospecteurs.findById(prospecteur.id()).orElseThrow();
    }

    /** Autorise ou retire la création sans validation (administrateur, ADR 0025). Tracé. */
    @Transactional
    public Prospecteur modifierCreationDirecte(UUID id, boolean actif, String par) {
        Prospecteur avant = parId(id);
        prospecteurs.modifierCreationDirecte(id, actif);
        audit.tracer(par, "PROSPECTEUR_CREATION_DIRECTE", "prospecteur:" + id,
                Map.of("creationDirecte", avant.creationDirecte()), Map.of("creationDirecte", actif));
        return parId(id);
    }

    @Transactional(readOnly = true)
    public List<Prospecteur> lister() {
        return prospecteurs.findAll();
    }

    @Transactional(readOnly = true)
    public Prospecteur parId(UUID id) {
        return prospecteurs.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Prospecteur", id));
    }

    @Transactional(readOnly = true)
    public Optional<Prospecteur> parTelephone(String telephone) {
        String tel = Telephones.normaliser(telephone);
        return tel == null ? Optional.empty() : prospecteurs.findByTelephone(tel);
    }
}
