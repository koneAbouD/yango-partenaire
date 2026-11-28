package ci.tmk.partenaire.application.domain.chauffeur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RegleModificationChauffeurTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 28);
    private static final IdentiteChauffeur AWA = new IdentiteChauffeur("Awa", "Koné", "+2250701020304", "CI1", "civ",
            LocalDate.of(2020, 1, 15), LocalDate.of(2030, 1, 15), LocalDate.of(1990, 5, 2), null);

    @Test
    void leProspecteurAQuinzeMinutesAPartirDeLaCreationChezYango() {
        Instant cree = Instant.parse("2026-11-28T10:00:00Z");
        Duration delai = Duration.ofMinutes(15);

        assertThatCode(() -> RegleModificationChauffeur.verifierDelaiProspecteur(cree, delai,
                Instant.parse("2026-11-28T10:14:59Z"))).doesNotThrowAnyException();
        assertThatThrownBy(() -> RegleModificationChauffeur.verifierDelaiProspecteur(cree, delai,
                Instant.parse("2026-11-28T10:15:00Z")))
                .isInstanceOf(ExceptionMetier.class)
                .hasFieldOrPropertyWithValue("code", "DELAI_MODIFICATION_DEPASSE")
                .hasMessageContaining("15 minutes après sa création chez Yango");
    }

    @Test
    void avantLaCreationChezYangoLeDelaiNeCourtPas() {
        assertThat(RegleModificationChauffeur.limiteProspecteur(null, Duration.ofMinutes(15))).isNull();
        assertThatCode(() -> RegleModificationChauffeur.verifierDelaiProspecteur(null, Duration.ofMinutes(15),
                Instant.parse("2027-01-01T00:00:00Z"))).doesNotThrowAnyException();
    }

    @Test
    void seulLeProfilCreeSeModifieChezYango() {
        assertThat(RegleModificationChauffeur.exigeYango(StatutInscription.SOUMISE)).isFalse();
        assertThat(RegleModificationChauffeur.exigeYango(StatutInscription.ECHEC_CREATION)).isFalse();
        assertThat(RegleModificationChauffeur.exigeYango(StatutInscription.CREEE)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = StatutInscription.class, names = {"VALIDEE", "CREATION_EN_COURS"})
    void pendantLaCreationLaModificationAttend(StatutInscription statut) {
        assertThatThrownBy(() -> RegleModificationChauffeur.exigeYango(statut))
                .hasFieldOrPropertyWithValue("code", "CREATION_EN_COURS");
    }

    @ParameterizedTest
    @EnumSource(value = StatutInscription.class, names = {"REJETEE", "REJETEE_DOUBLON", "FRAUDE"})
    void unDossierClosNeSeModifiePlus(StatutInscription statut) {
        assertThatThrownBy(() -> RegleModificationChauffeur.exigeYango(statut))
                .hasFieldOrPropertyWithValue("code", "DOSSIER_CLOS");
    }

    @Test
    void datesCoherentesExigeesParYango() {
        assertThatCode(() -> RegleModificationChauffeur.verifierDates(AWA, AUJOURDHUI)).doesNotThrowAnyException();
        assertThatThrownBy(() -> RegleModificationChauffeur.verifierDates(
                AWA.avec(modif(null, LocalDate.of(2026, 11, 28), null)), AUJOURDHUI))
                .hasFieldOrPropertyWithValue("code", "PERMIS_EXPIRE");
        assertThatThrownBy(() -> RegleModificationChauffeur.verifierDates(
                AWA.avec(modif(LocalDate.of(2026, 12, 1), null, null)), AUJOURDHUI))
                .hasFieldOrPropertyWithValue("code", "DATE_INVALIDE");
        assertThatThrownBy(() -> RegleModificationChauffeur.verifierDates(
                AWA.avec(modif(null, null, LocalDate.of(2021, 1, 1))), AUJOURDHUI))
                .hasMessageContaining("naissance");
    }

    @Test
    void lesDatesInconnuesSontLaisseesAYango() {
        var importe = new IdentiteChauffeur("Awa", "Koné", "+2250701020304", null, null, null, null, null, null);
        assertThatCode(() -> RegleModificationChauffeur.verifierDates(
                importe.avec(modif(null, LocalDate.of(2032, 1, 1), null)), AUJOURDHUI)).doesNotThrowAnyException();
    }

    @Test
    void seulCeQuiChangeEstRetenu() {
        var saisie = new ModificationChauffeur("Awa", "Kone", "+2250701020304", "CI2", null, null, null, null, null);
        ModificationChauffeur changements = saisie.differenceAvec(AWA);

        assertThat(changements.champs()).containsExactly("nom", "numeroPermis");
        assertThat(AWA.avec(changements).nom()).isEqualTo("Kone");
        assertThat(new ModificationChauffeur("Awa", null, null, null, null, null, null, null, null)
                .differenceAvec(AWA).vide()).isTrue();
    }

    private static ModificationChauffeur modif(LocalDate delivre, LocalDate expire, LocalDate naissance) {
        return new ModificationChauffeur(null, null, null, null, null, delivre, expire, naissance, null);
    }
}
