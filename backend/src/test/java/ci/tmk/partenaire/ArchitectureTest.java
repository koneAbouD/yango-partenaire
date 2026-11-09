package ci.tmk.partenaire;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Vérifie les frontières Spring Modulith et génère la documentation des modules (section 14). */
class ArchitectureTest {

    private final ApplicationModules modules = ApplicationModules.of(PartenaireApplication.class);

    @Test
    void lesFrontieresDesModulesSontRespectees() {
        modules.verify();
    }

    @Test
    void documenterLesModules() {
        new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
