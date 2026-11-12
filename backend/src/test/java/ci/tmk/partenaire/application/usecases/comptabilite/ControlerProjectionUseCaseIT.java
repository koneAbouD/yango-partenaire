package ci.tmk.partenaire.application.usecases.comptabilite;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class ControlerProjectionUseCaseIT extends TestIntegration {

    @Autowired
    ControlerProjectionUseCase controle;

    @Autowired
    JournalComptableService journal;

    @Autowired
    ApplicationEvents evenements;

    @Test
    void publieUnEvenementSeulementEnCasDEcart() {
        UUID chauffeur = UUID.randomUUID();
        journal.enregistrer(new PieceComptable("AVANCE", UUID.randomUUID().toString(), null, "test",
                List.of(LigneEcriture.debit(Comptes.creanceChauffeur(chauffeur), 3000),
                        LigneEcriture.credit(Comptes.YANGO, 3000))));

        assertThat(controle.executer()).isEmpty();
        assertThat(evenements.stream(EcartsSoldeDetectes.class)).isEmpty();

        jdbc.sql("UPDATE solde_chauffeur SET encours = 1 WHERE chauffeur_id = :id").param("id", chauffeur).update();
        try {
            assertThat(controle.executer()).hasSize(1);
            assertThat(evenements.stream(EcartsSoldeDetectes.class)).singleElement()
                    .satisfies(e -> assertThat(e.ecarts().getFirst().chauffeurId()).isEqualTo(chauffeur));
        } finally {
            jdbc.sql("UPDATE solde_chauffeur SET encours = 3000 WHERE chauffeur_id = :id").param("id", chauffeur).update();
        }
    }
}
