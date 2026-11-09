package ci.tmk.keycloak.otp;

import org.jboss.logging.Logger;

/** Développement uniquement : le code est écrit dans les logs Keycloak au lieu d'être envoyé. */
class EnvoyeurSmsJournal implements EnvoyeurSms {

    private static final Logger LOG = Logger.getLogger(EnvoyeurSmsJournal.class);

    @Override
    public void envoyer(String telephone, String message) {
        LOG.warnf("[SMS non envoyé — mode JOURNAL] %s : %s", telephone, message);
    }
}
