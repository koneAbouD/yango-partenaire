package ci.tmk.partenaire.application.domain.credit;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Calculs purs du crédit, testés unitairement. */
public final class RegleCredit {

    public record LigneEcheancier(int rang, long montant, Instant date) {
    }

    public record EcheanceOuverte(UUID id, long restant) {
    }

    public record Affectation(UUID echeanceId, long montant) {
    }

    private RegleCredit() {
    }

    /** Plafond − encours − demandes en attente, jamais négatif. */
    public static long creditDisponible(long plafond, long encours, long enAttente) {
        return Math.max(0, plafond - encours - enAttente);
    }

    /**
     * Répartit le montant en {@code n} versements réguliers sur le délai ; le dernier absorbe le reste de la
     * division pour que la somme soit exacte.
     */
    public static List<LigneEcheancier> echeancier(long montant, int n, Instant debut, Duration delai) {
        if (n < 1 || montant < n) {
            n = 1;
        }
        List<LigneEcheancier> lignes = new ArrayList<>(n);
        long part = montant / n;
        for (int rang = 1; rang <= n; rang++) {
            long valeur = rang == n ? montant - part * (n - 1) : part;
            Instant date = debut.plus(delai.multipliedBy(rang).dividedBy(n));
            lignes.add(new LigneEcheancier(rang, valeur, date));
        }
        return lignes;
    }

    /**
     * Imputation FIFO (section 4.2) : les échéances, déjà triées de la plus ancienne à la plus récente, sont
     * soldées dans l'ordre.
     */
    public static List<Affectation> imputerFifo(long montant, List<EcheanceOuverte> echeances) {
        List<Affectation> affectations = new ArrayList<>();
        long reste = montant;
        for (EcheanceOuverte echeance : echeances) {
            if (reste == 0) {
                break;
            }
            long part = Math.min(reste, echeance.restant());
            if (part > 0) {
                affectations.add(new Affectation(echeance.id(), part));
                reste -= part;
            }
        }
        return affectations;
    }

    /** Montant d'une retenue : min(dû, solde − bloqué − plancher), 0 sous le minimum. */
    public static long montantRetenue(long du, long solde, long soldeBloque, long plancher, long minimum) {
        long montant = Math.min(du, solde - soldeBloque - plancher);
        return montant < minimum ? 0 : montant;
    }
}
