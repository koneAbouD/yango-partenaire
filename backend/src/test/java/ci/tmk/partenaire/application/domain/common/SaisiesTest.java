package ci.tmk.partenaire.application.domain.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SaisiesTest {

    @Test
    void nettoyerRetireInvisiblesEtEspacesSuperflus() {
        assertThat(Saisies.nettoyer("  Awa​  ‮Koné\t ")).isEqualTo("Awa Koné");
        assertThat(Saisies.nettoyer("é")).as("forme composée").isEqualTo("é");
        assertThat(Saisies.nettoyer("ligne 1\nligne 2")).isEqualTo("ligne 1\nligne 2");
        assertThat(Saisies.nettoyer("\u0000\u0007")).isEmpty();
        assertThat(Saisies.nettoyer(null)).isNull();
    }

    @Test
    void nomsDePersonne() {
        assertThat("Awa").matches(Saisies.NOM_PERSONNE);
        assertThat("N'Guessan").matches(Saisies.NOM_PERSONNE);
        assertThat("Kouassi-Yao Jean-Marc").matches(Saisies.NOM_PERSONNE);
        assertThat("Éloïse").matches(Saisies.NOM_PERSONNE);
        assertThat("Awa2").doesNotMatch(Saisies.NOM_PERSONNE);
        assertThat("<script>").doesNotMatch(Saisies.NOM_PERSONNE);
        assertThat("-Awa").doesNotMatch(Saisies.NOM_PERSONNE);
        assertThat("A".repeat(61)).doesNotMatch(Saisies.NOM_PERSONNE);
    }

    @Test
    void documentsMarquesEtReferences() {
        assertThat("CI 0045-2231/B").matches(Saisies.NUMERO_DOCUMENT);
        assertThat("12").doesNotMatch(Saisies.NUMERO_DOCUMENT);
        assertThat("CI'; DROP").doesNotMatch(Saisies.NUMERO_DOCUMENT);
        assertThat("Mercedes-Benz").matches(Saisies.MARQUE_MODELE);
        assertThat("Classe E 220").matches(Saisies.MARQUE_MODELE);
        assertThat("Toyota{}").doesNotMatch(Saisies.MARQUE_MODELE);
        assertThat("OM-2026/11#45").matches(Saisies.REFERENCE);
        assertThat("<b>").doesNotMatch(Saisies.REFERENCE);
        assertThat("Photo floue, à refaire.").matches(Saisies.TEXTE_LIBRE);
        assertThat("<img src=x>").doesNotMatch(Saisies.TEXTE_LIBRE);
    }
}
