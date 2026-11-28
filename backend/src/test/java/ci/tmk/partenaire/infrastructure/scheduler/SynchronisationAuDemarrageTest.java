package ci.tmk.partenaire.infrastructure.scheduler;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;

import ci.tmk.partenaire.infrastructure.config.properties.YangoProperties;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class SynchronisationAuDemarrageTest {

    private final YangoScheduler jobs = mock(YangoScheduler.class);

    private static YangoProperties proprietes(boolean auDemarrage) {
        YangoProperties p = mock(YangoProperties.class);
        org.mockito.Mockito.when(p.synchronisation())
                .thenReturn(new YangoProperties.Synchronisation(500, Duration.ofMinutes(5), 500, auDemarrage));
        return p;
    }

    @Test
    void referentielPuisChauffeursPuisVehicules() {
        new SynchronisationAuDemarrage(jobs, proprietes(true)).synchroniser();

        InOrder ordre = inOrder(jobs);
        ordre.verify(jobs).synchroniserReferentiel();
        ordre.verify(jobs).chauffeursComplet();
        ordre.verify(jobs).vehiculesParc();
    }

    @Test
    void desactiveeRienNeSeLance() {
        new SynchronisationAuDemarrage(jobs, proprietes(false)).lancer();

        verifyNoInteractions(jobs);
    }

    @Test
    void uneErreurInattendueNeRemontePas() {
        doThrow(new IllegalStateException("base indisponible")).when(jobs).chauffeursComplet();

        new SynchronisationAuDemarrage(jobs, proprietes(true)).synchroniser();
    }
}
