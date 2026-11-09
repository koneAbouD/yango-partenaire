package ci.tmk.partenaire.yango;

import java.util.List;
import java.util.UUID;

/**
 * Point d'entrée de l'outbox Yango (section 7) : les modules métier planifient une écriture dans leur propre
 * transaction SQL ; l'appel réseau est fait plus tard par un job, jamais dans une transaction ouverte.
 */
public interface OperationYangoService {

    /**
     * Planifie une écriture sur le solde d'un chauffeur. Idempotent : planifier deux fois la même
     * ({@code type}, {@code refInterne}) renvoie la même opération.
     *
     * @return l'identifiant de l'opération à stocker côté métier (ex. {@code avance.operation_yango_id})
     */
    UUID planifierEcriture(TypeOperationYango type, UUID chauffeurId, String refInterne,
                           EcritureSoldeYango ecriture, String creePar);

    OperationYango lire(UUID operationId);

    /** Opérations en échec, en saisie manuelle ou en alerte (écran « intégration Yango »). */
    List<OperationYango> operationsAQuestionner(int limite);

    /** Relance administrative d'une opération en échec : nouveau jeton, nouvel envoi. */
    OperationYango relancer(UUID operationId, String par);

    /** Confirme une opération faite à la main dans le Control room (mode « saisie manuelle »). */
    OperationYango confirmerSaisieManuelle(UUID operationId, String referenceYango, String par);

    /** Abandonne une opération en saisie manuelle (elle ne sera pas faite). */
    OperationYango abandonner(UUID operationId, String motif, String par);
}
