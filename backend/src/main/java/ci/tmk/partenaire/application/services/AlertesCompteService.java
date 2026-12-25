package ci.tmk.partenaire.application.services;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;

/**
 * Alertes de sécurité du compte chauffeur, par notification push (ADR 0018) : pour qu'il réagisse vite si ce n'est
 * pas lui. À appeler dans une transaction ouverte (les notifications sont insérées, puis remises par le job d'envoi).
 */
public class AlertesCompteService {

    /** Statut Yango d'un véhicule en service ({@code cars/list}). */
    static final String EN_SERVICE = "working";

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("dd/MM 'à' HH'h'mm")
            .withZone(Horaires.FUSEAU_METIER);

    private final ChauffeurRepository chauffeurs;
    private final NotificationService notifications;
    private final Clock horloge;

    public AlertesCompteService(ChauffeurRepository chauffeurs, NotificationService notifications, Clock horloge) {
        this.chauffeurs = chauffeurs;
        this.notifications = notifications;
        this.horloge = horloge;
    }

    /**
     * Session ouverte par numéro de téléphone (première connexion d'un téléphone ou reconnexion). Sans effet pour un
     * prospecteur qui n'est pas chauffeur : les prospecteurs n'ont pas encore de notifications push.
     */
    public void nouvelleConnexion(String telephone, String appareil, String reference) {
        chauffeurs.findByTelephone(telephone).ifPresent(c -> notifications.envoyer(
                Destinataire.chauffeur(c.id(), c.telephone()), "CONNEXION_NOUVELLE", Set.of(Canal.PUSH),
                Map.of("appareil", appareil == null || appareil.isBlank() ? "téléphone" : appareil.trim(),
                        "heure", heure()),
                reference));
    }

    /**
     * Véhicule du chauffeur changé (par lui dans l'application, ou chez Yango). {@code nouveau} nul : le véhicule a
     * été retiré.
     */
    public void vehiculeChange(FicheChauffeur chauffeur, Vehicule ancien, Vehicule nouveau) {
        Destinataire destinataire = Destinataire.chauffeur(chauffeur.id(), chauffeur.telephone());
        String reference = "chauffeur:" + chauffeur.id();
        if (nouveau != null) {
            notifications.envoyer(destinataire, "VEHICULE_CHANGE", Set.of(Canal.PUSH),
                    Map.of("immatriculation", plaque(nouveau), "heure", heure()), reference);
        } else if (ancien != null) {
            notifications.envoyer(destinataire, "VEHICULE_RETIRE", Set.of(Canal.PUSH),
                    Map.of("immatriculation", plaque(ancien), "heure", heure()), reference);
        }
    }

    /** La gestion a lié un véhicule au chauffeur depuis le back-office (ADR 0030). */
    public void vehiculeAffecte(FicheChauffeur chauffeur, Vehicule nouveau) {
        notifications.envoyer(Destinataire.chauffeur(chauffeur.id(), chauffeur.telephone()), "VEHICULE_AFFECTE",
                Set.of(Canal.PUSH), Map.of("immatriculation", plaque(nouveau), "heure", heure()),
                "chauffeur:" + chauffeur.id());
    }

    /**
     * Le chauffeur a pris un véhicule du parc, qui peut être partagé ou en service (ADR 0016). Les autres
     * chauffeurs liés à ce véhicule sont prévenus ; s'il n'y en a aucun mais que Yango le dit en service, la
     * gestion est alertée.
     */
    public void vehiculePris(FicheChauffeur preneur, Vehicule vehicule, String statutYango) {
        List<FicheChauffeur> autres = chauffeurs.autresConducteurs(vehicule.yangoCarId(), preneur.id());
        String reference = "chauffeur:" + preneur.id();
        if (autres.isEmpty()) {
            if (EN_SERVICE.equals(statutYango)) {
                notifications.alerter("VEHICULE_PRIS_EN_SERVICE",
                        Map.of("nom", preneur.nomComplet(), "telephone", Telephones.masquer(preneur.telephone()),
                                "immatriculation", plaque(vehicule), "statut", statutYango),
                        reference, Roles.GESTIONNAIRE, Roles.ADMIN);
            }
            return;
        }
        String prenom = preneur.prenom() == null || preneur.prenom().isBlank() ? "Un chauffeur" : preneur.prenom();
        for (FicheChauffeur autre : autres) {
            notifications.envoyer(Destinataire.chauffeur(autre.id(), autre.telephone()), "VEHICULE_PRIS",
                    Set.of(Canal.PUSH), Map.of("prenom", prenom, "immatriculation", plaque(vehicule),
                            "heure", heure()), reference);
        }
    }

    /** Changement de numéro demandé, sur les téléphones du chauffeur (ADR 0037). */
    public void numeroDemande(FicheChauffeur chauffeur, String reference) {
        numero(chauffeur, "NUMERO_DEMANDE", Map.of("heure", heure()), reference);
    }

    public void numeroChange(FicheChauffeur chauffeur, String reference) {
        numero(chauffeur, "NUMERO_CHANGE", Map.of("heure", heure()), reference);
    }

    public void numeroRefuse(FicheChauffeur chauffeur, String motif, String reference) {
        numero(chauffeur, "NUMERO_REFUSE", Map.of("motif", motif), reference);
    }

    private void numero(FicheChauffeur chauffeur, String code, Map<String, Object> variables, String reference) {
        notifications.envoyer(Destinataire.chauffeur(chauffeur.id(), chauffeur.telephone()), code, Set.of(Canal.PUSH),
                variables, reference);
    }

    private static String plaque(Vehicule v) {
        return v.immatriculation() == null || v.immatriculation().isBlank() ? "sans plaque" : v.immatriculation();
    }

    private String heure() {
        return HEURE.format(horloge.instant());
    }
}
