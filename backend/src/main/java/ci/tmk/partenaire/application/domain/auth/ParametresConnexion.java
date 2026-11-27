package ci.tmk.partenaire.application.domain.auth;

import java.time.Duration;

/**
 * Plafond des connexions par numéro (ADR 0015).
 *
 * @param tentativesParNumero tentatives au plus pour un même numéro sur la fenêtre
 * @param tentativesParIp     tentatives au plus depuis une même adresse IP sur la fenêtre, tous numéros confondus
 * @param fenetre             durée de la fenêtre glissante
 * @param dureeValidation     délai laissé au valideur pour accepter une connexion sur un nouveau téléphone
 */
public record ParametresConnexion(int tentativesParNumero, int tentativesParIp, Duration fenetre,
                                  Duration dureeValidation) {
}
