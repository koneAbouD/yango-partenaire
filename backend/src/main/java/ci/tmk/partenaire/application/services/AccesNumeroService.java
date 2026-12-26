package ci.tmk.partenaire.application.services;

import ci.tmk.partenaire.application.domain.auth.ContenuJeton;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil.MotifRevocation;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Accès mobiles attachés à un numéro (ADR 0037) : sessions, téléphones autorisés et connexions en attente. Un numéro
 * qui quitte un chauffeur ne doit rien laisser derrière lui : attribué plus tard à un autre, l'ancien téléphone
 * ouvrirait son compte sans validation. À appeler dans la transaction qui écrit le nouveau numéro.
 */
public class AccesNumeroService {

    private static final Logger LOG = LoggerFactory.getLogger(AccesNumeroService.class);
    private static final int SESSIONS_LUES = 20;

    private final SessionAppareilRepository sessions;
    private final ValidationConnexionRepository validations;
    private final CompteMobileRepository comptes;
    private final Clock horloge;
    private final String clientConnexionNumero;

    /** @param clientConnexionNumero client Keycloak des jetons émis après une connexion par numéro */
    public AccesNumeroService(SessionAppareilRepository sessions, ValidationConnexionRepository validations,
                              CompteMobileRepository comptes, Clock horloge, String clientConnexionNumero) {
        this.sessions = sessions;
        this.validations = validations;
        this.comptes = comptes;
        this.horloge = horloge;
        this.clientConnexionNumero = clientConnexionNumero;
    }

    /**
     * Numéro changé ailleurs que par une demande (Control room, correction) : l'ancien est fermé si plus personne ne
     * le porte, le nouveau l'est toujours, car il a pu servir à un autre avant.
     */
    public void changer(String ancien, String nouveau, String par) {
        if (ancien != null && comptes.eligible(ancien).isEmpty()) {
            fermer(ancien, par);
        }
        if (nouveau != null) {
            fermer(nouveau, par);
        }
    }

    /**
     * Transfert du compte d'un numéro à l'autre : tout est fermé des deux côtés. {@code appareilId}, le téléphone du
     * chauffeur, reste autorisé sous le nouveau numéro s'il a encore sa session ouverte sous l'ancien.
     */
    public void transferer(String ancien, String nouveau, String appareilId, String par) {
        Instant maintenant = horloge.instant();
        boolean garder = appareilId != null && sessions.parTelephone(ancien, SESSIONS_LUES).stream()
                .anyMatch(s -> s.active(maintenant) && appareilId.equals(s.appareilId()));
        fermer(ancien, par);
        fermer(nouveau, par);
        if (garder) {
            validations.enregistrerAppareil(nouveau, appareilId, maintenant, par);
        }
    }

    /**
     * Un compte mobile n'entre que par la connexion par numéro, qui fait valider chaque téléphone (ADR 0017) : ni par
     * mot de passe, ni avec un jeton de VTC Manager, dont le compte est partagé. Et son jeton doit être postérieur au
     * dernier changement de titulaire du numéro, comme à l'ouverture du compte sur un autre téléphone (ADR 0042).
     */
    public void verifierJeton(ContenuJeton jeton) {
        if (jeton.telephone() == null) {
            return;
        }
        if (!jeton.gestion() && jeton.client() != null && !jeton.client().equals(clientConnexionNumero)) {
            throw new AuthentificationRefuseeException("CONNEXION_PAR_NUMERO",
                    "Connectez-vous avec votre numéro de téléphone dans l'application.");
        }
        // Un jeton n'est daté qu'à la seconde : celle du changement est refusée.
        sessions.numeroFermeLe(jeton.telephone()).map(le -> le.truncatedTo(ChronoUnit.SECONDS))
                .filter(le -> jeton.emisLe() == null || !jeton.emisLe().isAfter(le))
                .ifPresent(le -> {
                    throw AuthentificationRefuseeException.numeroChange();
                });
        // Date lue dans le premier jeton du nouveau téléphone : même horloge (Keycloak), et ce jeton-là reste valable.
        if (clientConnexionNumero.equals(jeton.client())) {
            sessions.jetonsDepuis(jeton.telephone())
                    .filter(le -> jeton.emisLe() == null || jeton.emisLe().isBefore(le))
                    .ifPresent(le -> {
                        throw AuthentificationRefuseeException.telephoneRemplace();
                    });
        }
    }

    /** Jetons que Keycloak vient d'émettre : refusés, leur session y est fermée aussi. */
    public Jetons verifierOuFermer(Jetons jetons, ContenuJeton contenu, KeycloakAuthPort keycloak) {
        try {
            verifierJeton(contenu);
            return jetons;
        } catch (AuthentificationRefuseeException refus) {
            if (jetons.jetonRafraichissement() != null) {
                try {
                    keycloak.deconnecter(jetons.jetonRafraichissement());
                } catch (RuntimeException e) {
                    LOG.warn("Session Keycloak refusée mais non fermée : {}", e.getMessage());
                }
            }
            throw refus;
        }
    }

    private void fermer(String telephone, String par) {
        sessions.revoquerOuvertes(telephone, horloge.instant(), MotifRevocation.NUMERO_CHANGE, par);
        validations.oublierAppareils(telephone);
        sessions.fermerNumero(telephone, horloge.instant());
    }
}
