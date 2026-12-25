package ci.tmk.partenaire.application.domain.auth;

import java.time.Duration;

import ci.tmk.partenaire.application.exception.ExceptionMetier;

/**
 * @param actif            {@code false} : la connexion par code WhatsApp est fermée (ADR 0037)
 * @param longueurCode     nombre de chiffres du code OTP
 * @param dureeCode        validité d'un code
 * @param envoisParHeure   codes envoyés au plus par numéro et par heure
 * @param tentativesMax    essais de saisie d'un même code
 */
public record ParametresAuthentification(boolean actif, int longueurCode, Duration dureeCode, int envoisParHeure,
                                         int tentativesMax) {

    /** Un code reçu par WhatsApp ouvrirait un compte sans la validation du nouveau téléphone (ADR 0017). */
    public void exigerActif() {
        if (!actif) {
            throw new ExceptionMetier("CODE_DESACTIVE", "La connexion par code WhatsApp n'est plus disponible.");
        }
    }
}
