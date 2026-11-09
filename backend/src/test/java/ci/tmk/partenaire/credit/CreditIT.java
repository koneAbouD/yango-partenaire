package ci.tmk.partenaire.credit;

import static ci.tmk.partenaire.support.StubsYango.TRANSACTIONS_V3;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ci.tmk.partenaire.chauffeur.internal.SynchronisationChauffeurs;
import ci.tmk.partenaire.commun.ExceptionMetier;
import ci.tmk.partenaire.comptabilite.Comptes;
import ci.tmk.partenaire.comptabilite.JournalComptable;
import ci.tmk.partenaire.credit.internal.RetenueAutomatique;
import ci.tmk.partenaire.credit.internal.SuiviEcheances;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import ci.tmk.partenaire.yango.internal.TraitementOutboxYango;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CreditIT extends TestIntegration {

    private static final Duration ATTENTE = Duration.ofSeconds(10);

    @Autowired
    CreditService credit;

    @Autowired
    IndicateursCredit indicateurs;

    @Autowired
    JournalComptable journal;

    @Autowired
    TraitementOutboxYango outbox;

    @Autowired
    RetenueAutomatique retenueAutomatique;

    @Autowired
    SuiviEcheances suivi;

    @Autowired
    SynchronisationChauffeurs synchronisationChauffeurs;

    // ------------------------------------------------------------------ outils

    private Avance attendreStatut(UUID avanceId, StatutAvance statut) {
        await().atMost(ATTENTE).until(() -> credit.lire(avanceId).statut() == statut);
        return credit.lire(avanceId);
    }

    /** Demande, valide et fait aboutir la recharge chez Yango : la dette est ouverte. */
    private Avance avanceEnCours(UUID chauffeurId, long montant) {
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-" + UUID.randomUUID(), 1, "success"));
        Avance avance = credit.demander(chauffeurId, montant, "gestionnaire.a", null);
        if (avance.statut() == StatutAvance.DEMANDEE) {
            credit.valider(avance.id(), "gestionnaire.a");
        }
        outbox.envoyerOperationsEnAttente();
        return attendreStatut(avance.id(), StatutAvance.EN_COURS);
    }

    private void decalerEcheances(UUID avanceId, String intervalle) {
        jdbc.sql("UPDATE echeance SET date_echeance = now() + CAST(:i AS interval) WHERE avance_id = :a")
                .param("i", intervalle).param("a", avanceId).update();
    }

    private long notifications(String gabarit, String canal) {
        return jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = :g AND canal = :c")
                .param("g", gabarit).param("c", canal).query(Long.class).single();
    }

    // ------------------------------------------------------------------ scénarios d'acceptation

    @Test
    void scenario1_bronzeSansDetteNePeutPasDemanderPlusQueSonPlafond() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");

        assertThatThrownBy(() -> credit.demander(chauffeur, 12_000, "chauffeur", null))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> {
                    assertThat(e.code()).isEqualTo("CREDIT_INSUFFISANT");
                    assertThat(e.getMessage()).contains("10000");
                });
        assertThat(credit.situation(chauffeur).creditDisponible()).isEqualTo(10_000);
    }

    @Test
    void scenario2_deuxDemandesSimultaneesNeDepassentPasLePlafond() throws Exception {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<Object>> resultats = new ArrayList<>();
        try (ExecutorService executeur = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2; i++) {
                resultats.add(executeur.submit(() -> {
                    depart.await();
                    try {
                        return credit.demander(chauffeur, 6_000, "chauffeur", null);
                    } catch (ExceptionMetier e) {
                        return e;
                    }
                }));
            }
            depart.countDown();
        }
        List<Object> issues = new ArrayList<>();
        for (Future<Object> r : resultats) {
            issues.add(r.get());
        }

        assertThat(issues).filteredOn(Avance.class::isInstance).hasSize(1);
        assertThat(issues).filteredOn(ExceptionMetier.class::isInstance).singleElement()
                .satisfies(e -> assertThat(((ExceptionMetier) e).code()).isEqualTo("CREDIT_INSUFFISANT"));
        assertThat(credit.situation(chauffeur).enAttente()).isEqualTo(6_000);
    }

    @Test
    void scenario3_echecYangoNeCreeNiDetteNiEcriture() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        Avance avance = credit.demander(chauffeur, 5_000, "chauffeur", null);
        credit.valider(avance.id(), "gestionnaire.a");
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-fail", 1, "fail"));

        outbox.envoyerOperationsEnAttente();

        Avance echec = attendreStatut(avance.id(), StatutAvance.ECHEC_RECHARGE);
        assertThat(echec.echeances()).isEmpty();
        assertThat(journal.encoursChauffeur(chauffeur)).isZero();
        assertThat(journal.solde(Comptes.creanceChauffeur(chauffeur))).isZero();
        assertThat(credit.situation(chauffeur).enAttente()).isZero();
        assertThat(notifications("RECHARGE_ECHEC", "BACKOFFICE")).isEqualTo(1);
    }

    @Test
    void scenario5_retenuePartielleProtegeeParBalanceMin() {
        String yangoId = "drv-ret-" + UUID.randomUUID().toString().substring(0, 6);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", yangoId, true);
        Avance avance = avanceEnCours(chauffeur, 5_000);
        decalerEcheances(avance.id(), "-1 minute");
        YANGO.stubFor(get(urlPathEqualTo("/v1/parks/contractors/blocked-balance"))
                .willReturn(okJson("{\"balance\": \"3000.0000\", \"blocked_balance\": \"0.0000\", \"details\": {}}")));
        YANGO.resetRequests();

        assertThat(retenueAutomatique.executer()).isEqualTo(1);
        assertThat(retenueAutomatique.executer()).as("une seule retenue en cours par chauffeur").isZero();
        outbox.envoyerOperationsEnAttente();

        YANGO.verify(postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)).withRequestBody(equalToJson("""
                {"contractor_profile_id": "%s", "amount": "-2000", "condition": {"balance_min": "3000"},
                 "data": {"kind": "other"}}
                """.formatted(yangoId), true, true)));
        await().atMost(ATTENTE).until(() -> credit.lire(avance.id()).statut() == StatutAvance.PARTIELLEMENT_REMBOURSEE);
        Echeance echeance = credit.lire(avance.id()).echeances().getFirst();
        assertThat(echeance.statut()).isEqualTo(StatutEcheance.PARTIELLEMENT_REMBOURSEE);
        assertThat(echeance.montantRembourse()).isEqualTo(2_000);
        assertThat(credit.remboursements(chauffeur, 10)).singleElement()
                .satisfies(r -> assertThat(r.canal()).isEqualTo(CanalRemboursement.RETENUE_YANGO));
        assertThat(journal.encoursChauffeur(chauffeur)).isEqualTo(3_000);
        assertThat(notifications("RETENUE_EFFECTUEE", "PUSH")).isEqualTo(1);
    }

    @Test
    void scenario6_remboursementImputeEnFifoSurDeuxAvances() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        Avance premiere = avanceEnCours(chauffeur, 3_000);
        Avance seconde = avanceEnCours(chauffeur, 4_000);

        // Le journal n'est jamais vidé entre les tests : caissier propre à ce test.
        String caissier = "caissier-" + UUID.randomUUID();
        Remboursement remboursement = credit.rembourserEnEspeces(chauffeur, 5_000, "reçu 42", caissier, "cle-r-1");

        assertThat(credit.lire(premiere.id()).statut()).isEqualTo(StatutAvance.SOLDEE);
        Avance apres = credit.lire(seconde.id());
        assertThat(apres.statut()).isEqualTo(StatutAvance.PARTIELLEMENT_REMBOURSEE);
        assertThat(apres.resteDu()).isEqualTo(2_000);
        assertThat(journal.encoursChauffeur(chauffeur)).isEqualTo(2_000);
        assertThat(journal.solde(Comptes.caisse(caissier))).isEqualTo(5_000);
        // Même clé d'idempotence : même remboursement, rien de plus.
        assertThat(credit.rembourserEnEspeces(chauffeur, 5_000, "reçu 42", caissier, "cle-r-1").id())
                .isEqualTo(remboursement.id());
        assertThatThrownBy(() -> credit.rembourserEnEspeces(chauffeur, 2_001, null, "caissier.b", null))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("TROP_PERCU"));
    }

    @Test
    void scenario7_chauffeurFiredAvecDetteOuvertePasseEnContentieux() {
        String yangoId = "drv-fired-" + UUID.randomUUID().toString().substring(0, 6);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", yangoId, false);
        Avance avance = avanceEnCours(chauffeur, 4_000);
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(okJson(StubsYango.pageProfils(1,
                StubsYango.profil(yangoId, "Awa", "Koné", Donnees.telephone(jdbc, chauffeur), "fired", "0.0000")))));

        synchronisationChauffeurs.synchroniser(true);

        attendreStatut(avance.id(), StatutAvance.CONTENTIEUX);
        assertThat(notifications("CONTENTIEUX_AUTOMATIQUE", "BACKOFFICE")).isEqualTo(1);
    }

    // ------------------------------------------------------------------ règles complémentaires

    @Test
    void parcoursCompletAvecValidationManuelleEtOuvertureDeLaDette() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");

        Avance demandee = credit.demander(chauffeur, 5_000, "chauffeur", "cle-a-1");
        assertThat(demandee.statut()).isEqualTo(StatutAvance.DEMANDEE);
        assertThat(credit.demander(chauffeur, 5_000, "chauffeur", "cle-a-1").id()).isEqualTo(demandee.id());
        assertThat(notifications("AVANCE_A_VALIDER", "BACKOFFICE")).isEqualTo(1);

        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-ok", 1, "success"));
        assertThat(credit.valider(demandee.id(), "gestionnaire.a").statut()).isEqualTo(StatutAvance.RECHARGE_EN_COURS);
        outbox.envoyerOperationsEnAttente();

        Avance enCours = attendreStatut(demandee.id(), StatutAvance.EN_COURS);
        assertThat(enCours.referenceYango()).isEqualTo("tx-ok");
        assertThat(enCours.echeances()).singleElement().satisfies(e -> {
            assertThat(e.montant()).isEqualTo(5_000);
            assertThat(Duration.between(enCours.debutLe(), e.dateEcheance())).isEqualTo(Duration.ofHours(48));
        });
        SituationChauffeur situation = credit.situation(chauffeur);
        assertThat(situation.encours()).isEqualTo(5_000);
        assertThat(situation.enAttente()).isZero();
        assertThat(situation.creditDisponible()).isEqualTo(5_000);
        assertThat(situation.montantProchaineEcheance()).isEqualTo(5_000);
        assertThat(notifications("RECHARGE_EFFECTUEE", "PUSH")).isEqualTo(1);
    }

    @Test
    void validationAutomatiqueSelonLeNiveauEtEcheancierEnDeuxFois() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "OR");

        Avance avance = credit.demander(chauffeur, 9_000, "chauffeur", null);

        assertThat(avance.statut()).isEqualTo(StatutAvance.RECHARGE_EN_COURS);
        assertThat(avance.validePar()).isEqualTo("systeme");
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-or", 1, "success"));
        outbox.envoyerOperationsEnAttente();
        assertThat(attendreStatut(avance.id(), StatutAvance.EN_COURS).echeances())
                .extracting(Echeance::montant).containsExactly(4_500L, 4_500L);
    }

    @Test
    void doubleValidationAuDelaDuSecondSeuil() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "PLATINE");
        Avance avance = credit.demander(chauffeur, 40_000, "gestionnaire.a", null);
        assertThat(avance.statut()).isEqualTo(StatutAvance.DEMANDEE);

        assertThat(credit.valider(avance.id(), "gestionnaire.a").statut()).isEqualTo(StatutAvance.DEMANDEE);
        assertThatThrownBy(() -> credit.valider(avance.id(), "gestionnaire.a"))
                .isInstanceOfSatisfying(ExceptionMetier.class,
                        e -> assertThat(e.code()).isEqualTo("DOUBLE_VALIDATION_REQUISE"));
        assertThat(credit.valider(avance.id(), "gestionnaire.b").statut()).isEqualTo(StatutAvance.RECHARGE_EN_COURS);
    }

    @Test
    void refusLibereLeCreditReserve() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        Avance avance = credit.demander(chauffeur, 8_000, "chauffeur", null);

        assertThatThrownBy(() -> credit.refuser(avance.id(), " ", "gestionnaire.a")).isInstanceOf(ExceptionMetier.class);
        assertThat(credit.refuser(avance.id(), "Dossier incomplet", "gestionnaire.a").statut())
                .isEqualTo(StatutAvance.REFUSEE);
        assertThat(credit.situation(chauffeur).creditDisponible()).isEqualTo(10_000);
        assertThatThrownBy(() -> credit.valider(avance.id(), "gestionnaire.a")).isInstanceOf(ExceptionMetier.class);
    }

    @Test
    void plafondPersonnaliseEtBlocageApresTroisJoursDeRetard() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        jdbc.sql("UPDATE chauffeur SET plafond_personnalise = 15000 WHERE id = :id").param("id", chauffeur).update();
        Avance avance = avanceEnCours(chauffeur, 12_000);

        decalerEcheances(avance.id(), "-4 days");

        assertThatThrownBy(() -> credit.demander(chauffeur, 1_000, "chauffeur", null))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> {
                    assertThat(e.code()).isEqualTo("AVANCE_BLOQUEE");
                    assertThat(e.getMessage()).contains("retard");
                });
        assertThat(credit.situation(chauffeur).motifsBlocage()).isNotEmpty();
    }

    @Test
    void relancesParPalierSansDoublonPuisContentieuxAJ30() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        Avance avance = avanceEnCours(chauffeur, 5_000);

        decalerEcheances(avance.id(), "12 hours");
        suivi.executer();
        suivi.executer();
        assertThat(notifications("RELANCE_J_MOINS_1", "PUSH")).isEqualTo(1);
        assertThat(notifications("RELANCE_J_MOINS_1", "SMS")).isEqualTo(1);

        decalerEcheances(avance.id(), "-4 days");
        suivi.executer();
        assertThat(credit.lire(avance.id()).statut()).isEqualTo(StatutAvance.EN_RETARD);
        assertThat(credit.lire(avance.id()).echeances().getFirst().statut()).isEqualTo(StatutEcheance.EN_RETARD);
        assertThat(notifications("RELANCE_J_PLUS_3", "SMS")).isEqualTo(1);
        assertThat(notifications("RELANCE_J_PLUS_3", "BACKOFFICE")).isEqualTo(1);
        assertThat(notifications("RELANCE_J", "WHATSAPP")).as("palier dépassé, non envoyé").isZero();

        decalerEcheances(avance.id(), "-16 days");
        suivi.executer();
        assertThat(notifications("CONTENTIEUX_PROPOSE", "BACKOFFICE")).isEqualTo(1);
        assertThat(indicateurs.dettesEnRetard(10)).singleElement().satisfies(d -> {
            assertThat(d.contentieuxPropose()).isTrue();
            assertThat(d.joursRetard()).isEqualTo(16);
        });

        decalerEcheances(avance.id(), "-31 days");
        suivi.executer();
        assertThat(credit.lire(avance.id()).statut()).isEqualTo(StatutAvance.CONTENTIEUX);

        // Un remboursement en retard reste possible et solde la dette.
        credit.rembourserEnEspeces(chauffeur, 5_000, null, "caissier.b", null);
        assertThat(credit.lire(avance.id()).statut()).isEqualTo(StatutAvance.SOLDEE);
    }

    @Test
    void remiseDeDetteAvecDoubleValidation() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        Avance avance = avanceEnCours(chauffeur, 6_000);
        credit.rembourserEnEspeces(chauffeur, 1_000, null, "caissier.b", null);

        credit.annuler(avance.id(), "Accident du chauffeur", "admin.a");
        assertThatThrownBy(() -> credit.annuler(avance.id(), "Accident du chauffeur", "admin.a"))
                .isInstanceOfSatisfying(ExceptionMetier.class,
                        e -> assertThat(e.code()).isEqualTo("DOUBLE_VALIDATION_REQUISE"));
        Avance annulee = credit.annuler(avance.id(), "Accident du chauffeur", "admin.b");

        assertThat(annulee.statut()).isEqualTo(StatutAvance.ANNULEE);
        assertThat(journal.encoursChauffeur(chauffeur)).isZero();
        assertThat(jdbc.sql("""
                SELECT montant FROM ecriture_journal WHERE type_operation = 'REMISE_DETTE' AND ref_operation = :ref
                   AND compte = :compte
                """).param("ref", avance.id().toString()).param("compte", Comptes.REMISES).query(Long.class).single())
                .isEqualTo(5_000);
    }

    @Test
    void tableauDeBordEtCoherenceComptable() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        avanceEnCours(chauffeur, 7_000);
        credit.rembourserEnEspeces(chauffeur, 2_000, null, "caissier.b", null);
        credit.demander(chauffeur, 1_000, "chauffeur", null);

        TableauDeBordCredit tableau = indicateurs.tableauDeBord();

        assertThat(tableau.encoursTotal()).isGreaterThanOrEqualTo(5_000);
        assertThat(tableau.avancesAValider()).isEqualTo(1);
        assertThat(tableau.topDebiteurs()).extracting(TableauDeBordCredit.Debiteur::chauffeurId).contains(chauffeur);
        assertThat(tableau.encoursParGestionnaire()).extracting(TableauDeBordCredit.EncoursGestionnaire::gestionnaire)
                .contains("gestionnaire.a");
        assertThat(credit.avances(Optional.of(chauffeur), Optional.empty(), 10)).hasSize(2);
        assertThat(journal.controlerProjection()).isEmpty();
    }
}
