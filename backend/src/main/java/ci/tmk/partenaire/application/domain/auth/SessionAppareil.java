package ci.tmk.partenaire.application.domain.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Session d'un téléphone (ADR 0029) : rouvre la session au déverrouillage par code, sans dépendre des délais de
 * session Keycloak. Les jetons ne sont connus que du téléphone ; la base n'en garde que les empreintes.
 *
 * @param appareil   libellé lisible (« Android », « iPhone »)
 * @param expireLe   fin de la fenêtre glissante, repoussée à chaque réouverture
 * @param revoqueeLe {@code null} tant que la session est ouverte
 */
public record SessionAppareil(UUID id, String telephone, String appareilId, String appareil, Instant creeLe,
                              Instant utiliseeLe, Instant expireLe, Instant revoqueeLe,
                              MotifRevocation motifRevocation, String revoqueePar) {

    public boolean active(Instant maintenant) {
        return revoqueeLe == null && maintenant.isBefore(expireLe);
    }

    /** Pourquoi une session d'appareil a été fermée. */
    public enum MotifRevocation {
        /** Une connexion par numéro a ouvert une nouvelle session (un seul téléphone actif par compte). */
        NOUVELLE_CONNEXION,
        DECONNEXION,
        /** Révoquée depuis le back-office (téléphone perdu, volé, changé). */
        GESTION,
        /** Un jeton déjà remplacé a été présenté : il a été copié. */
        REUTILISATION,
        /** Jeton présenté par un autre téléphone que le sien. */
        AUTRE_APPAREIL,
        EXPIREE,
        /** Plus aucun chauffeur ni prospecteur actif sous ce numéro. */
        COMPTE_INACTIF,
        /** Le compte a changé de numéro (ADR 0037) : reconnexion avec le nouveau. */
        NUMERO_CHANGE
    }

    /** Lequel des jetons de la session a été présenté. */
    public enum Jeton {
        COURANT, PROPOSE, RETIRE
    }

    /** Session trouvée par l'empreinte d'un jeton, et lequel de ses jetons a été présenté. */
    public record Presentation(SessionAppareil session, Jeton jeton) {
    }
}
