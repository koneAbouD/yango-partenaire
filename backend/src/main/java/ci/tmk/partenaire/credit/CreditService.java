package ci.tmk.partenaire.credit;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditService {

    /**
     * Demande d'avance (section 4.1) : crédit disponible calculé sous verrou par chauffeur.
     *
     * @param cleIdempotence une même clé renvoie la même avance
     */
    Avance demander(UUID chauffeurId, long montant, String par, String cleIdempotence);

    /** Valide (double validation au-dessus du second seuil) puis planifie la recharge Yango. */
    Avance valider(UUID avanceId, String par);

    Avance refuser(UUID avanceId, String motif, String par);

    /** Remise de dette : un premier administrateur demande, un second confirme (section 4.2). */
    Avance annuler(UUID avanceId, String motif, String par);

    /** Passage en contentieux décidé par l'administrateur (proposé à J+15). */
    Avance passerEnContentieux(UUID avanceId, String motif, String par);

    /** Remboursement en espèces encaissé par un gestionnaire, imputé en FIFO. */
    Remboursement rembourserEnEspeces(UUID chauffeurId, long montant, String reference, String par,
                                      String cleIdempotence);

    Avance lire(UUID avanceId);

    List<Avance> avances(Optional<UUID> chauffeurId, Optional<StatutAvance> statut, int limite);

    List<Remboursement> remboursements(UUID chauffeurId, int limite);

    SituationChauffeur situation(UUID chauffeurId);
}
