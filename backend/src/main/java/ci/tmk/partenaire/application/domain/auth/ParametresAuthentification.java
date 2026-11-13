package ci.tmk.partenaire.application.domain.auth;

import java.time.Duration;

/**
 * @param longueurCode     nombre de chiffres du code OTP
 * @param dureeCode        validité d'un code
 * @param envoisParHeure   codes envoyés au plus par numéro et par heure
 * @param tentativesMax    essais de saisie d'un même code
 */
public record ParametresAuthentification(int longueurCode, Duration dureeCode, int envoisParHeure,
                                         int tentativesMax) {
}
