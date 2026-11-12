package ci.tmk.partenaire.application.domain.yango;

import java.time.Duration;

/**
 * @param chevauchement    marge appliquée à la fenêtre incrémentale des profils pour ne rien manquer
 * @param fenetreActivite  fenêtre relue à chaque synchronisation incrémentale de l'activité (3 h)
 */
public record ParametresSynchronisation(int taillePageProfils, Duration chevauchement, Duration fenetreActivite) {
}
