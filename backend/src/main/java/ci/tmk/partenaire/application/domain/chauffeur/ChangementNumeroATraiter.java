package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Instant;

/**
 * Changement de numéro vu par l'administrateur qui le vérifie (ADR 0037).
 *
 * @param prospecteur       le numéro est aussi celui d'un prospecteur, qui suivra
 * @param dernierChangement précédent changement de ce chauffeur, {@code null} s'il n'y en a pas : à l'administrateur
 *                          de juger s'il est trop récent
 */
public record ChangementNumeroATraiter(DemandeChangementNumero demande, String nom, boolean prospecteur,
                                       int essaisRestants, Instant dernierChangement) {
}
