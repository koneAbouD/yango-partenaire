package ci.tmk.partenaire.application.domain.auth;

import java.time.Duration;

/**
 * Plafond des connexions par numéro (ADR 0015) et session d'appareil (ADR 0029).
 *
 * @param tentativesParNumero  tentatives au plus pour un même numéro sur la fenêtre
 * @param tentativesParIp      tentatives au plus depuis une même adresse IP sur la fenêtre, tous numéros confondus
 * @param fenetre              durée de la fenêtre glissante
 * @param dureeValidation      délai laissé au valideur pour accepter une connexion sur un nouveau téléphone
 * @param dureeSessionAppareil sans réouverture pendant ce délai, la session d'appareil expire et il faut se
 *                             reconnecter (fenêtre glissante)
 */
public record ParametresConnexion(int tentativesParNumero, int tentativesParIp, Duration fenetre,
                                  Duration dureeValidation, Duration dureeSessionAppareil) {
}
