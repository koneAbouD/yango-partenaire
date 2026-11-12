package ci.tmk.partenaire.application.domain.prospection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.exception.ExceptionMetier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculCommissionsTest {

    /** Barème de la section 6.3 / 6.4 (identique à la version 1 en base). */
    static final BaremeProspection BAREME = new BaremeProspection(1, Instant.parse("2026-01-01T00:00:00Z"),
            2000, 10, 14, 3000, 60, 30, new BigDecimal("0.10"), 3,
            List.of(new BaremeProspection.Palier(1, 10, BigDecimal.ZERO),
                    new BaremeProspection.Palier(11, 25, new BigDecimal("0.2")),
                    new BaremeProspection.Palier(26, null, new BigDecimal("0.4"))),
            List.of(new BaremeProspection.CoefficientQualite(new BigDecimal("0.10"), false, BigDecimal.ONE),
                    new BaremeProspection.CoefficientQualite(new BigDecimal("0.20"), true, new BigDecimal("0.8")),
                    new BaremeProspection.CoefficientQualite(null, true, new BigDecimal("0.5"))),
            90);

    static final YearMonth NOVEMBRE = YearMonth.of(2026, 11);
    static final YearMonth OCTOBRE = YearMonth.of(2026, 10);

    private static SuiviChauffeurApporte chauffeur(YearMonth creation, boolean active, boolean retenu, long marge,
                                                   boolean dejaPrime, boolean enRetard) {
        LocalDate jour = creation.atDay(10);
        return new SuiviChauffeurApporte(UUID.randomUUID(), creation, active ? jour : null, retenu ? jour.plusDays(20) : null,
                dejaPrime && active, dejaPrime && retenu, marge, false, enRetard, false, 1);
    }

    private static long total(List<LigneCommission> lignes, TypeCommission type) {
        return lignes.stream().filter(l -> l.type() == type).mapToLong(LigneCommission::montant).sum();
    }

    @Test
    void exempleSection65_primesDuMois() {
        // 20 inscrits, 15 activés, 10 retenus ; rétention atteinte le 30 octobre.
        List<SuiviChauffeurApporte> chauffeurs = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            chauffeurs.add(chauffeur(OCTOBRE, i < 15, i < 10, 0, false, false));
        }

        List<LigneCommission> lignes = CalculCommissions.calculer(BAREME, OCTOBRE, chauffeurs, List.of());

        assertThat(total(lignes, TypeCommission.ACTIVATION)).isEqualTo(30_000);
        assertThat(total(lignes, TypeCommission.RETENTION)).isEqualTo(30_000);
        assertThat(total(lignes, TypeCommission.BONUS_PALIER)).isEqualTo(12_000);
        assertThat(lignes.stream().mapToLong(LigneCommission::montant).sum()).isEqualTo(72_000);
    }

    @Test
    void exempleSection65_commissionRecurrenteDesTroisMoisSuivants() {
        // Les 10 chauffeurs retenus génèrent 15 000 FCFA de marge chacun ; primes déjà versées en octobre.
        List<SuiviChauffeurApporte> chauffeurs = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            chauffeurs.add(chauffeur(OCTOBRE, true, i < 10, i < 10 ? 15_000 : 0, true, false));
        }

        for (int m = 1; m <= 3; m++) {
            List<LigneCommission> lignes = CalculCommissions.calculer(BAREME, OCTOBRE.plusMonths(m), chauffeurs, List.of());
            assertThat(lignes).allMatch(l -> l.type() == TypeCommission.RECURRENTE);
            assertThat(total(lignes, TypeCommission.RECURRENTE)).as("mois +%d", m).isEqualTo(15_000);
        }
        assertThat(CalculCommissions.calculer(BAREME, OCTOBRE.plusMonths(4), chauffeurs, List.of())).isEmpty();
        assertThat(CalculCommissions.calculer(BAREME, OCTOBRE, chauffeurs, List.of())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "0.0999, 1", "0.10, 0.8", "0.20, 0.8", "0.2001, 0.5", "1, 0.5"})
    void coefficientQualiteSansTrou(String taux, String attendu) {
        assertThat(BAREME.coefficientQualite(new BigDecimal(taux))).isEqualByComparingTo(attendu);
    }

    @Test
    void coefficientQualiteAppliqueALaRecurrente() {
        // 2 chauffeurs en retard sur 10 = 20 % → coefficient 0,8.
        List<SuiviChauffeurApporte> chauffeurs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            chauffeurs.add(chauffeur(OCTOBRE, true, true, 10_000, true, i < 2));
        }

        List<LigneCommission> lignes = CalculCommissions.calculer(BAREME, NOVEMBRE, chauffeurs, List.of());

        assertThat(total(lignes, TypeCommission.RECURRENTE)).isEqualTo(10 * 800);
    }

    @ParameterizedTest
    @CsvSource({"10, 0", "11, 0.2", "25, 0.2", "26, 0.4", "0, 0"})
    void paliersMensuels(int activations, String majoration) {
        assertThat(BAREME.majoration(activations)).isEqualByComparingTo(majoration);
    }

    @Test
    void primeUneSeuleFoisEtPasAvantLeSeuil() {
        SuiviChauffeurApporte dejaPrime = chauffeur(OCTOBRE, true, false, 0, true, false);
        SuiviChauffeurApporte pasActive = chauffeur(NOVEMBRE, false, false, 0, false, false);
        SuiviChauffeurApporte activeLeMoisProchain = new SuiviChauffeurApporte(UUID.randomUUID(), NOVEMBRE,
                LocalDate.of(2026, 12, 2), null, false, false, 0, false, false, false, 1);

        assertThat(CalculCommissions.calculer(BAREME, NOVEMBRE,
                List.of(dejaPrime, pasActive, activeLeMoisProchain), List.of())).isEmpty();
    }

    @Test
    void scenario9_repriseNegativePourUnChauffeurFrauduleux() {
        UUID chauffeur = UUID.randomUUID();
        SuiviChauffeurApporte fraudeur = new SuiviChauffeurApporte(chauffeur, OCTOBRE, LocalDate.of(2026, 10, 12),
                null, false, false, 20_000, false, false, true, 1);
        List<CommissionAReprendre> aReprendre = List.of(
                new CommissionAReprendre(UUID.randomUUID(), chauffeur, TypeCommission.ACTIVATION, 2000, "2026-10"));

        List<LigneCommission> lignes = CalculCommissions.calculer(BAREME, NOVEMBRE, List.of(fraudeur), aReprendre);

        assertThat(lignes).singleElement().satisfies(l -> {
            assertThat(l.type()).isEqualTo(TypeCommission.REPRISE);
            assertThat(l.montant()).isEqualTo(-2000);
            assertThat(l.commissionReprise()).isEqualTo(aReprendre.getFirst().commissionId());
        });
    }

    @Test
    void dateDAtteinteDesSeuilsDansLeDelai() {
        LocalDate creation = LocalDate.of(2026, 10, 1);
        var courses = new java.util.HashMap<LocalDate, Integer>();
        for (int j = 0; j < 30; j++) {
            courses.put(creation.plusDays(j), 2);
        }
        var apporte = new ChauffeurApporte(UUID.randomUUID(), Instant.parse("2026-09-30T10:00:00Z"), creation, courses,
                0, false, false, false, false, false);

        SuiviChauffeurApporte suivi = SuiviChauffeurApporte.depuis(apporte, BAREME);

        assertThat(suivi.activationAtteinteLe()).isEqualTo(creation.plusDays(4));
        assertThat(suivi.retentionAtteinteLe()).isEqualTo(creation.plusDays(29));
        courses.put(creation.plusDays(29), 1);
        assertThat(SuiviChauffeurApporte.depuis(apporte, BAREME).retentionAtteinteLe())
                .as("59 courses en 30 jours : pas de rétention").isNull();
    }

    @Test
    void transitionsDuPipeline() {
        assertThat(StatutInscription.SOUMISE.verifierTransition(StatutInscription.VALIDEE)).isEqualTo(StatutInscription.VALIDEE);
        assertThat(StatutInscription.CREEE.verifierTransition(StatutInscription.FRAUDE)).isEqualTo(StatutInscription.FRAUDE);
        assertThatThrownBy(() -> StatutInscription.SOUMISE.verifierTransition(StatutInscription.CREEE))
                .isInstanceOf(ExceptionMetier.class);
        assertThatThrownBy(() -> StatutInscription.REJETEE.verifierTransition(StatutInscription.VALIDEE))
                .isInstanceOf(ExceptionMetier.class);
    }
}
