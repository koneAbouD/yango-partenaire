package ci.tmk.partenaire.application.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.EcartSolde;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.exception.ExceptionComptable;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;

class JournalComptableServiceIT extends TestIntegration {

    @Autowired
    JournalComptableService journal;

    private PieceComptable avance(UUID chauffeur, long montant) {
        return new PieceComptable("AVANCE", UUID.randomUUID().toString(), "Avance de recharge", "test",
                List.of(LigneEcriture.debit(Comptes.creanceChauffeur(chauffeur), montant),
                        LigneEcriture.credit(Comptes.YANGO, montant)));
    }

    @Test
    void uneAvanceAugmenteLEncoursDansLaMemeTransaction() {
        UUID chauffeur = UUID.randomUUID();

        journal.enregistrer(avance(chauffeur, 5000));
        journal.enregistrer(new PieceComptable("REMBOURSEMENT", UUID.randomUUID().toString(), null, "test",
                List.of(LigneEcriture.debit(Comptes.caisse("caissier1"), 2000),
                        LigneEcriture.credit(Comptes.creanceChauffeur(chauffeur), 2000))));

        assertThat(journal.encoursChauffeur(chauffeur)).isEqualTo(3000);
        assertThat(journal.solde(Comptes.creanceChauffeur(chauffeur))).isEqualTo(3000);
        assertThat(journal.encoursChauffeur(UUID.randomUUID())).isZero();
    }

    @Test
    void uneOperationNeSeComptabiliseQuUneFois() {
        UUID chauffeur = UUID.randomUUID();
        PieceComptable piece = avance(chauffeur, 5000);
        journal.enregistrer(piece);

        assertThatThrownBy(() -> journal.enregistrer(piece)).isInstanceOf(ExceptionComptable.class);
        assertThat(journal.encoursChauffeur(chauffeur)).isEqualTo(5000);
    }

    @Test
    void leJournalEstImmuable() {
        journal.enregistrer(avance(UUID.randomUUID(), 1000));

        assertThatThrownBy(() -> jdbc.sql("UPDATE ecriture_journal SET montant = 1").update())
                .isInstanceOf(DataAccessException.class).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM ecriture_journal").update())
                .isInstanceOf(DataAccessException.class).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM piece_comptable").update())
                .isInstanceOf(DataAccessException.class).hasMessageContaining("immuable");
    }

    @Test
    void contrePassationParEcritureInverse() {
        UUID chauffeur = UUID.randomUUID();
        UUID piece = journal.enregistrer(avance(chauffeur, 4000));

        journal.contrePasser(piece, "Remise de dette validée", "admin");

        assertThat(journal.encoursChauffeur(chauffeur)).isZero();
        assertThatThrownBy(() -> journal.contrePasser(piece, "Encore", "admin")).isInstanceOf(ExceptionComptable.class);
        assertThatThrownBy(() -> journal.contrePasser(UUID.randomUUID(), "Inconnue", "admin"))
                .isInstanceOf(ci.tmk.partenaire.application.exception.RessourceIntrouvableException.class);
    }

    @Test
    void pieceDesequilibreeRefusee() {
        assertThatThrownBy(() -> new PieceComptable("AVANCE", "x", null, "test",
                List.of(LigneEcriture.debit(Comptes.YANGO, 100), LigneEcriture.credit(Comptes.FRAIS, 90))))
                .isInstanceOf(ExceptionComptable.class).hasMessageContaining("déséquilibrée");
        assertThatThrownBy(() -> LigneEcriture.debit(Comptes.YANGO, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void controleSansEcartSurMilleOperationsAleatoires() {
        // Scénario d'acceptation 10.
        Random aleatoire = new Random(20261109);
        List<UUID> chauffeurs = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            chauffeurs.add(UUID.randomUUID());
        }
        List<UUID> pieces = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            UUID chauffeur = chauffeurs.get(aleatoire.nextInt(chauffeurs.size()));
            long montant = 100 + aleatoire.nextInt(20_000);
            String creance = Comptes.creanceChauffeur(chauffeur);
            int type = aleatoire.nextInt(10);
            if (type < 4) {
                pieces.add(journal.enregistrer(avance(chauffeur, montant)));
            } else if (type < 6) {
                journal.enregistrer(new PieceComptable("REMBOURSEMENT", UUID.randomUUID().toString(), null, "test",
                        List.of(LigneEcriture.debit(Comptes.mobileMoney(Comptes.OperateurMobileMoney.WAVE), montant),
                                LigneEcriture.credit(creance, montant))));
            } else if (type < 8) {
                journal.enregistrer(new PieceComptable("RETENUE", UUID.randomUUID().toString(), null, "test",
                        List.of(LigneEcriture.debit(Comptes.YANGO, montant), LigneEcriture.credit(creance, montant))));
            } else if (type == 8 && !pieces.isEmpty()) {
                journal.contrePasser(pieces.remove(aleatoire.nextInt(pieces.size())), "Correction", "test");
            } else {
                // Compensation entre deux chauffeurs dans une même pièce.
                UUID autre = chauffeurs.get(aleatoire.nextInt(chauffeurs.size()));
                journal.enregistrer(new PieceComptable("COMPENSATION", UUID.randomUUID().toString(), null, "test",
                        List.of(LigneEcriture.debit(creance, montant),
                                LigneEcriture.credit(Comptes.creanceChauffeur(autre), montant))));
            }
        }

        assertThat(journal.controlerProjection()).isEmpty();
    }

    @Test
    void controleDetecteUneProjectionFaussee() {
        UUID chauffeur = UUID.randomUUID();
        journal.enregistrer(avance(chauffeur, 5000));
        jdbc.sql("UPDATE solde_chauffeur SET encours = 4000 WHERE chauffeur_id = :id").param("id", chauffeur).update();

        assertThat(journal.controlerProjection()).containsExactly(new EcartSolde(chauffeur, 4000, 5000));

        jdbc.sql("UPDATE solde_chauffeur SET encours = 5000 WHERE chauffeur_id = :id").param("id", chauffeur).update();
    }
}
