package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;

import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;

/**
 * Ferme la session Keycloak (hors ligne comprise) : le jeton de rafraîchissement ne sert plus. Le jeton d'appareil
 * éventuel (ADR 0029) est révoqué aussi : le code ne rouvrira plus rien sur ce téléphone.
 */
public class DeconnecterUseCase {

    private final KeycloakAuthPort keycloak;
    private final SessionAppareilRepository sessions;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public DeconnecterUseCase(KeycloakAuthPort keycloak, SessionAppareilRepository sessions,
                              ExecuteurTransactionnel transaction, Clock horloge) {
        this.keycloak = keycloak;
        this.sessions = sessions;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public void executer(String jetonRafraichissement, String jetonAppareil) {
        if (jetonAppareil != null && !jetonAppareil.isBlank()) {
            transaction.executer(() -> sessions.parEmpreinteVerrouillee(JetonSuivi.empreinte(jetonAppareil))
                    .filter(p -> p.jeton() != SessionAppareil.Jeton.RETIRE)
                    .ifPresent(p -> sessions.revoquer(p.session().id(), horloge.instant(),
                            SessionAppareil.MotifRevocation.DECONNEXION, null)));
        }
        if (jetonRafraichissement != null && !jetonRafraichissement.isBlank()) {
            keycloak.deconnecter(jetonRafraichissement);
        }
    }
}
