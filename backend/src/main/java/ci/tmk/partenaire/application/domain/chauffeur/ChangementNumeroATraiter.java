package ci.tmk.partenaire.application.domain.chauffeur;

/**
 * Changement de numéro vu par l'administrateur qui le vérifie (ADR 0037).
 *
 * @param prospecteur le numéro est aussi celui d'un prospecteur, qui suivra
 */
public record ChangementNumeroATraiter(DemandeChangementNumero demande, String nom, boolean prospecteur,
                                       int essaisRestants) {
}
