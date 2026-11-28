package ci.tmk.partenaire.application.services;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurACreer;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prépare la création du profil Yango d'une inscription. Les données personnelles ne sont déchiffrées qu'au
 * moment de l'envoi : l'outbox ne stocke que l'identifiant de l'inscription.
 */
public class ProfilYangoService {

    private final InscriptionRepository inscriptions;
    private final IdentiteService identites;
    private final ParametresProspection conf;
    private final Clock horloge;

    public ProfilYangoService(InscriptionRepository inscriptions, IdentiteService identites,
                              ParametresProspection conf, Clock horloge) {
        this.inscriptions = inscriptions;
        this.identites = identites;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Transactional(readOnly = true)
    public ProfilChauffeurACreer preparer(UUID inscriptionId) {
        InscriptionProspect i = inscriptions.findById(inscriptionId)
                .orElseThrow(() -> new RessourceIntrouvableException("Inscription", inscriptionId));
        IdentiteDechiffree identite = identites.devoiler(inscriptions.identite(inscriptionId).orElseThrow());
        return new ProfilChauffeurACreer(i.prenom(), i.nom(), identite.telephone(), i.permisPays(),
                identite.numeroPermis(), i.permisDelivreLe(), i.permisExpireLe(), i.dateNaissance(), i.conduitDepuis(),
                LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER)), conf.workRuleBienvenue(), conf.limiteSolde());
    }

    /** Véhicule du dossier à créer dans le parc (ADR 0019). */
    @Transactional(readOnly = true)
    public VehiculeACreer vehicule(UUID inscriptionId) {
        return inscriptions.findById(inscriptionId).map(InscriptionProspect::vehicule)
                .orElseThrow(() -> new RessourceIntrouvableException("Véhicule de l'inscription", inscriptionId));
    }
}
