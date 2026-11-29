package ci.tmk.partenaire.infrastructure.yango;

import java.util.EnumMap;
import java.util.Map;

import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;

/**
 * Couleurs d'un véhicule telles que la Fleet API les attend : une liste fermée de libellés russes, héritée de la
 * plateforme Yandex. Seul endroit où ces libellés apparaissent.
 */
final class CouleursYango {

    private static final Map<CouleurVehicule, String> VERS_YANGO = new EnumMap<>(Map.ofEntries(
            Map.entry(CouleurVehicule.BLANC, "Белый"),
            Map.entry(CouleurVehicule.NOIR, "Черный"),
            Map.entry(CouleurVehicule.GRIS, "Серый"),
            Map.entry(CouleurVehicule.BEIGE, "Бежевый"),
            Map.entry(CouleurVehicule.JAUNE, "Желтый"),
            Map.entry(CouleurVehicule.ORANGE, "Оранжевый"),
            Map.entry(CouleurVehicule.ROUGE, "Красный"),
            Map.entry(CouleurVehicule.ROSE, "Розовый"),
            Map.entry(CouleurVehicule.VIOLET, "Фиолетовый"),
            Map.entry(CouleurVehicule.BLEU, "Синий"),
            Map.entry(CouleurVehicule.BLEU_CLAIR, "Голубой"),
            Map.entry(CouleurVehicule.VERT, "Зеленый"),
            Map.entry(CouleurVehicule.MARRON, "Коричневый")));

    private CouleursYango() {
    }

    static String versYango(CouleurVehicule couleur) {
        return VERS_YANGO.get(couleur);
    }

    /** Couleur de la liste fermée, ou {@code null} pour un libellé inconnu. */
    static CouleurVehicule depuisYango(String libelle) {
        return VERS_YANGO.entrySet().stream().filter(e -> e.getValue().equals(libelle)).map(Map.Entry::getKey)
                .findFirst().orElse(null);
    }
}
