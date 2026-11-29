package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil.MotifRevocation;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;

/**
 * Téléphones d'un chauffeur ou d'un prospecteur, vus par la gestion (ADR 0029) : la gestion ferme la session d'un
 * téléphone perdu, volé ou changé ; ce téléphone devra refaire une connexion complète.
 */
public class GererSessionsAppareilUseCase {

    private static final int LIMITE = 20;

    private final SessionAppareilRepository sessions;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public GererSessionsAppareilUseCase(SessionAppareilRepository sessions, ExecuteurTransactionnel transaction,
                                        Clock horloge) {
        this.sessions = sessions;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    /** Les plus récentes d'abord, ouvertes ou non. */
    public List<SessionAppareil> lister(String telephoneSaisi) {
        String telephone = Telephones.normaliserIvoirien(telephoneSaisi);
        if (telephone == null) {
            throw new ExceptionMetier("TELEPHONE_INVALIDE", "Numéro attendu : 10 chiffres, par exemple 07 00 00 00 00");
        }
        return transaction.executer(() -> sessions.parTelephone(telephone, LIMITE));
    }

    public void revoquer(UUID id, String par) {
        transaction.executer(() -> {
            sessions.parId(id).orElseThrow(() -> new RessourceIntrouvableException("Session d'appareil", id));
            sessions.revoquer(id, horloge.instant(), MotifRevocation.GESTION, par);
        });
    }
}
