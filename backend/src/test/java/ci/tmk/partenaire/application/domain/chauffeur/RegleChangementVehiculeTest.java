package ci.tmk.partenaire.application.domain.chauffeur;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.RegleChangementVehicule.Refus;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import org.junit.jupiter.api.Test;

class RegleChangementVehiculeTest {

    private final UUID moi = UUID.randomUUID();
    private final Vehicule actuel = new Vehicule("car-actuel", "1000AB01", "Kia", "Rio");

    private static VehiculeParcYango vehicule(String id, String statut) {
        return new VehiculeParcYango(id, "2001CI01", "Toyota", "Yaris", 2021, null, statut);
    }

    private Optional<String> code(VehiculeParcYango demande, Optional<UUID> conducteur) {
        return RegleChangementVehicule.refus(moi, actuel, demande, conducteur).map(Refus::code);
    }

    @Test
    void vehiculeLibreOuALArretAccepte() {
        assertThat(code(vehicule("car-1", "no_driver"), Optional.empty())).isEmpty();
        assertThat(code(vehicule("car-1", "not_working"), Optional.empty())).isEmpty();
        // Lié à moi dans la base (synchronisation en retard) : rien ne l'interdit.
        assertThat(code(vehicule("car-1", "not_working"), Optional.of(moi))).isEmpty();
        assertThat(RegleChangementVehicule.refus(moi, null, vehicule("car-1", "no_driver"), Optional.empty())).isEmpty();
    }

    @Test
    void refusMotives() {
        assertThat(code(vehicule("car-actuel", "working"), Optional.of(moi))).contains("DEJA_VOTRE_VEHICULE");
        assertThat(code(vehicule("car-1", "no_driver"), Optional.of(UUID.randomUUID()))).contains("VEHICULE_DEJA_PRIS");
        assertThat(code(vehicule("car-1", "working"), Optional.empty())).contains("VEHICULE_DEJA_PRIS");
        assertThat(code(vehicule("car-1", "repairing"), Optional.empty())).contains("VEHICULE_INDISPONIBLE");
        assertThat(code(vehicule("car-1", "pending"), Optional.empty())).contains("VEHICULE_INDISPONIBLE");
        assertThat(code(vehicule("car-1", null), Optional.empty())).contains("VEHICULE_INDISPONIBLE");
    }
}
