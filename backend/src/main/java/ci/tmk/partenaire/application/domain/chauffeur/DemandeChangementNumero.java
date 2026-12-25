package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Demande de changement de numéro d'un chauffeur (ADR 0037).
 *
 * @param appareilId téléphone d'où vient la demande, qui reste autorisé sous le nouveau numéro ; {@code null} si la
 *                   gestion l'a créée
 * @param essais     numéros dictés qui ne correspondaient pas
 * @param motif      motif du refus, ou de l'acceptation quand l'ancien numéro est injoignable
 */
public record DemandeChangementNumero(UUID id, UUID chauffeurId, String ancienTelephone, String nouveauTelephone,
                                      Origine origine, String appareilId, String demandePar, Statut statut,
                                      Instant creeLe, Instant expireLe, int essais, String motif, Instant traiteLe,
                                      String traitePar) {

    public enum Origine {
        APPLICATION, GESTION
    }

    /** {@code EN_COURS} : acceptée, écriture chez Yango en cours. */
    public enum Statut {
        EN_ATTENTE, EN_COURS, ACCEPTEE, REFUSEE, ANNULEE, EXPIREE
    }

    /** Résultat de l'appel de la gestion à l'ancien numéro. */
    public enum AncienNumero {
        CONFIRME, INJOIGNABLE
    }

    public boolean expiree(Instant maintenant) {
        return statut == Statut.EXPIREE || (statut == Statut.EN_ATTENTE && !maintenant.isBefore(expireLe));
    }

    public boolean enAttente(Instant maintenant) {
        return statut == Statut.EN_ATTENTE && maintenant.isBefore(expireLe);
    }

    /**
     * Créée par la gestion, une demande est acceptée par une autre personne que son auteur : seul, il pourrait donner le
     * compte d'un chauffeur à n'importe quel numéro. Un administrateur peut agir seul.
     */
    public boolean secondePersonneRequise(String par, boolean administrateur) {
        return origine == Origine.GESTION && !administrateur && demandePar.equalsIgnoreCase(par);
    }

    /** Écriture interrompue (arrêt du serveur) : passé ce délai, l'acceptation peut être refaite. */
    public boolean interrompue(Instant maintenant, Duration delai) {
        return statut == Statut.EN_COURS && traiteLe != null && traiteLe.plus(delai).isBefore(maintenant);
    }
}
