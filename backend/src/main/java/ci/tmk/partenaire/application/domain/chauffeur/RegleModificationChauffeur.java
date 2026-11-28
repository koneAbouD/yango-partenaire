package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.exception.ExceptionMetier;

/**
 * Règles de modification d'un chauffeur (ADR 0026) : qui peut modifier, quand, et ce que Yango accepte.
 */
public final class RegleModificationChauffeur {

    private RegleModificationChauffeur() {
    }

    /**
     * Le dossier se modifie-t-il chez Yango ? {@code false} : profil pas encore créé (dossier soumis, ou création
     * refusée et à relancer), seule la base change et la création reprendra les nouvelles valeurs ; {@code true} :
     * profil créé, Yango d'abord. Pendant l'envoi du profil, ou sur un dossier clos, la modification est refusée.
     */
    public static boolean exigeYango(StatutInscription statut) {
        return switch (statut) {
            case SOUMISE, ECHEC_CREATION -> false;
            case CREEE -> true;
            case VALIDEE, CREATION_EN_COURS -> throw new ExceptionMetier("CREATION_EN_COURS",
                    "Le profil du chauffeur est en cours de création chez Yango : réessayez dans un instant.");
            case REJETEE, REJETEE_DOUBLON, FRAUDE -> throw new ExceptionMetier("DOSSIER_CLOS",
                    "Ce dossier est clos : le chauffeur ne peut plus être modifié.");
        };
    }

    /**
     * Fin de la fenêtre du prospecteur : {@code delai} après la création du profil chez Yango ; {@code null} tant
     * que le profil n'est pas créé (le dossier reste alors modifiable par lui).
     */
    public static Instant limiteProspecteur(Instant profilCreeLe, Duration delai) {
        return profilCreeLe == null ? null : profilCreeLe.plus(delai);
    }

    public static void verifierDelaiProspecteur(Instant profilCreeLe, Duration delai, Instant maintenant) {
        Instant limite = limiteProspecteur(profilCreeLe, delai);
        if (limite != null && !maintenant.isBefore(limite)) {
            throw new ExceptionMetier("DELAI_MODIFICATION_DEPASSE", "Le chauffeur n'est modifiable que "
                    + delai.toMinutes() + " minutes après sa création chez Yango : adressez-vous à la gestion.");
        }
    }

    /**
     * Cohérence exigée par Yango sur le permis et les dates. Une date inconnue localement ({@code null}) n'est pas
     * contrôlée ici : Yango tranche avec la valeur qu'il détient.
     */
    public static void verifierDates(IdentiteChauffeur cible, LocalDate aujourdhui) {
        LocalDate delivre = cible.permisDelivreLe();
        LocalDate expire = cible.permisExpireLe();
        if (delivre != null && delivre.isAfter(aujourdhui)) {
            throw new ExceptionMetier("DATE_INVALIDE", "La date de délivrance du permis est dans le futur");
        }
        if (expire != null && !expire.isAfter(aujourdhui)) {
            throw new ExceptionMetier("PERMIS_EXPIRE", "Le permis de conduire est expiré");
        }
        if (delivre != null && expire != null && !expire.isAfter(delivre)) {
            throw new ExceptionMetier("DATE_INVALIDE", "Le permis doit expirer après sa date de délivrance");
        }
        LocalDate naissance = cible.dateNaissance();
        if (naissance != null && (!naissance.isBefore(aujourdhui) || (delivre != null && !naissance.isBefore(delivre)))) {
            throw new ExceptionMetier("DATE_INVALIDE", "La date de naissance doit précéder la délivrance du permis");
        }
        if (cible.conduitDepuis() != null && cible.conduitDepuis().isAfter(aujourdhui)) {
            throw new ExceptionMetier("DATE_INVALIDE", "La date de début de conduite est dans le futur");
        }
    }
}
