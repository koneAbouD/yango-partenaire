package ci.tmk.partenaire.application.domain.yango;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Year;

import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import org.junit.jupiter.api.Test;

class ModificationVehiculeTest {

    private static final Year ANNEE = Year.of(2026);
    private static final DetailVehiculeYango ACTUEL = new DetailVehiculeYango("car-1", "AB-123-CD-01", "Kia", "Rio",
            2019, CouleurVehicule.BLANC, "Белый", BoiteVitesses.MANUELLE, "working", "car-1");

    @Test
    void videsInchangesEtSaisieNormalisee() {
        var m = ModificationVehicule.saisie("  Toyota  ", "", null, null, "ab 777 cd 01", null, " ", ANNEE);

        assertThat(m).isEqualTo(new ModificationVehicule("Toyota", null, null, null, "AB777CD01", null, null));
    }

    @Test
    void neGardeQueCeQuiChange() {
        var m = ModificationVehicule.saisie("Kia", "Picanto", 2019, CouleurVehicule.BLANC, "AB123CD01",
                BoiteVitesses.AUTOMATIQUE, "working", ANNEE).changementsPar(ACTUEL);

        assertThat(m).isEqualTo(new ModificationVehicule(null, "Picanto", null, null, null, BoiteVitesses.AUTOMATIQUE,
                null));
        assertThat(ModificationVehicule.saisie("Kia", null, null, null, "AB-123-CD-01", null, null, ANNEE)
                .changementsPar(ACTUEL).vide()).isTrue();
        assertThat(ACTUEL.apres(m, null).modele()).isEqualTo("Picanto");
        assertThat(ACTUEL.apres(m, null).couleurYango()).isEqualTo("Белый");
    }

    @Test
    void refus() {
        assertThatThrownBy(() -> ModificationVehicule.saisie(null, null, 2028, null, null, null, null, ANNEE))
                .isInstanceOf(ExceptionMetier.class).hasMessageContaining("Année");
        assertThatThrownBy(() -> ModificationVehicule.saisie(null, null, null, null, "XYZ", null, null, ANNEE))
                .isInstanceOf(ExceptionMetier.class);
        assertThatThrownBy(() -> ModificationVehicule.saisie("K@a", null, null, null, null, null, null, ANNEE))
                .isInstanceOf(ExceptionMetier.class);
        assertThatThrownBy(() -> ModificationVehicule.saisie(null, null, null, null, null, null, "pending", ANNEE))
                .isInstanceOf(ExceptionMetier.class).hasMessageContaining("garage");
    }
}
