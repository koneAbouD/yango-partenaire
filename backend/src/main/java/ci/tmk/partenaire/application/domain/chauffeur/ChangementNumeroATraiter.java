package ci.tmk.partenaire.application.domain.chauffeur;

/**
 * Changement de numéro vu par la gestion (ADR 0037).
 *
 * @param prospecteur            le numéro est aussi celui d'un prospecteur, qui suivra
 * @param secondePersonneRequise celui qui consulte a créé la demande : un autre doit l'accepter
 */
public record ChangementNumeroATraiter(DemandeChangementNumero demande, String nom, boolean prospecteur,
                                       int essaisRestants, boolean secondePersonneRequise) {
}
