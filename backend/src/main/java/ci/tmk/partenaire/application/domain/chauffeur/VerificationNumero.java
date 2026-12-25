package ci.tmk.partenaire.application.domain.chauffeur;

/**
 * Vérifications faites au téléphone par la gestion avant d'accepter un changement de numéro (ADR 0037).
 *
 * @param identiteVerifiee permis et date de naissance contrôlés ; exigé si l'ancien numéro est injoignable
 * @param numeroDicte      nouveau numéro, tel que dicté par le chauffeur au téléphone
 */
public record VerificationNumero(DemandeChangementNumero.AncienNumero ancienNumero, boolean identiteVerifiee,
                                 String motif, String numeroDicte) {
}
