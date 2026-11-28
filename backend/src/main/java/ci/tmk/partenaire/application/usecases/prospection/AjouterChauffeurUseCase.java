package ci.tmk.partenaire.application.usecases.prospection;

import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ajout d'un chauffeur depuis le back-office (ADR 0023) : le dossier est saisi par la gestion puis validé d'office,
 * dans la même transaction ; la création du profil Yango (et du véhicule apporté) part par l'outbox.
 */
public class AjouterChauffeurUseCase {

    private final InscrireChauffeurUseCase inscription;
    private final ValiderInscriptionUseCase validation;

    public AjouterChauffeurUseCase(InscrireChauffeurUseCase inscription, ValiderInscriptionUseCase validation) {
        this.inscription = inscription;
        this.validation = validation;
    }

    @Transactional
    public InscriptionProspect executer(String par, NouvelleInscription dossier) {
        InscriptionProspect saisi = inscription.enregistrerParGestion(par, dossier);
        // Renvoi du même dossier (double clic, coupure) : déjà validé, rien à refaire.
        return saisi.statut() == StatutInscription.SOUMISE ? validation.valider(saisi.id(), par) : saisi;
    }
}
