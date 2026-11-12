package ci.tmk.partenaire.infrastructure.yango;

import java.util.function.Predicate;

import ci.tmk.partenaire.application.exception.YangoApiException;

/** Prédicat du disjoncteur : seules les erreurs transitoires comptent comme pannes. */
public class PanneYango implements Predicate<Throwable> {

    @Override
    public boolean test(Throwable erreur) {
        return erreur instanceof YangoApiException e && e.transitoire();
    }
}
