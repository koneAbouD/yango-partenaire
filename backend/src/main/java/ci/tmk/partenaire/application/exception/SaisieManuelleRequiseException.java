package ci.tmk.partenaire.application.exception;

/**
 * Levée par le client « manuel » : l'opération doit être faite par le gestionnaire dans le Control room,
 * puis confirmée avec sa référence.
 */
public class SaisieManuelleRequiseException extends RuntimeException {

    public SaisieManuelleRequiseException() {
        super("Écriture Yango à saisir manuellement dans le Control room");
    }
}
