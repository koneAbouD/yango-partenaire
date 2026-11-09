package ci.tmk.partenaire.yango.internal;

import java.util.function.Predicate;

import ci.tmk.partenaire.yango.YangoApiException;

/** Prédicat du disjoncteur : seules les erreurs transitoires comptent comme pannes. */
public class PanneYango implements Predicate<Throwable> {

    @Override
    public boolean test(Throwable erreur) {
        return erreur instanceof YangoApiException e && e.transitoire();
    }
}
