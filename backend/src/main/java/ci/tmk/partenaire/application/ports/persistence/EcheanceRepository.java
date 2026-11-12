package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.CandidatRetenue;
import ci.tmk.partenaire.application.domain.credit.Echeance;
import ci.tmk.partenaire.application.domain.credit.EcheanceSuivie;
import ci.tmk.partenaire.application.domain.credit.PalierRelance;

/** Échéances ouvertes : imputation, retards, relances, retenues. */
public interface EcheanceRepository {

    /** Échéances ouvertes d'un chauffeur, ordre FIFO (date, demande, rang), verrouillées. */
    List<Echeance> ouvertesFifoPourMiseAJour(UUID chauffeurId);

    /** Ajoute un montant remboursé ; l'échéance passe {@code SOLDEE} ou partiellement remboursée. */
    void imputer(UUID remboursementId, UUID echeanceId, long montant);

    Optional<Echeance> prochaineOuverte(UUID chauffeurId);

    Optional<Instant> plusAncienneOuverte(UUID chauffeurId);

    /** Somme restante des échéances ouvertes arrivées à {@code limite}. */
    long duAu(UUID chauffeurId, Instant limite);

    List<CandidatRetenue> candidatsRetenue(Instant limite);

    /** Passe en retard les échéances dépassées ; renvoie les avances concernées. */
    List<UUID> marquerRetards(Instant maintenant);

    List<EcheanceSuivie> ouvertesJusqua(Instant horizon);

    /** Enregistre la relance ; {@code false} si elle avait déjà été envoyée. */
    boolean enregistrerRelance(UUID echeanceId, PalierRelance palier);
}
