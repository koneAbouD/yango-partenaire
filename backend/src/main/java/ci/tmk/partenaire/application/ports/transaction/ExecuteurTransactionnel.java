package ci.tmk.partenaire.application.ports.transaction;

import java.util.function.Supplier;

/**
 * Transaction courte et explicite, pour les cas d'usage qui appellent Yango hors transaction puis
 * enregistrent le résultat (section 7 : jamais d'appel réseau dans une transaction SQL ouverte).
 */
public interface ExecuteurTransactionnel {

    <T> T executer(Supplier<T> traitement);

    default void executer(Runnable traitement) {
        executer(() -> {
            traitement.run();
            return null;
        });
    }
}
