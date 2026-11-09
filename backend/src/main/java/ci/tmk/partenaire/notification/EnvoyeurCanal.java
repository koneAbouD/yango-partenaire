package ci.tmk.partenaire.notification;

import java.util.List;

/**
 * Fournisseur d'un canal (FCM, passerelle SMS, WhatsApp Business). Une exception = nouvelle tentative plus tard.
 */
public interface EnvoyeurCanal {

    Canal canal();

    /**
     * @param jetonsPush appareils du chauffeur (canal PUSH uniquement)
     */
    void envoyer(String telephone, List<String> jetonsPush, String titre, String contenu);
}
