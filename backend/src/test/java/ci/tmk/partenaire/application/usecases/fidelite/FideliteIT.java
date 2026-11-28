package ci.tmk.partenaire.application.usecases.fidelite;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.fidelite.Gain;
import ci.tmk.partenaire.application.domain.fidelite.PeriodeEvaluation;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.usecases.yango.TraiterOutboxYangoUseCase;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class FideliteIT extends TestIntegration {

    private static final String PROFIL = "/v2/parks/contractors/driver-profile";
    private static final ZoneId ABIDJAN = ZoneId.of("Africa/Abidjan");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 2);
    private static final PeriodeEvaluation SEMAINE_45 = new PeriodeEvaluation("2026-W45", LUNDI, LUNDI.plusDays(6));

    @Autowired
    GererPromotionsUseCase promotions;

    @Autowired
    EvaluerPromotionsUseCase evaluation;

    @Autowired
    GererRecompensesUseCase recompenses;

    @Autowired
    RecalculerNiveauxUseCase niveaux;

    @Autowired
    CrediterPointsUseCase crediterPoints;

    @Autowired
    EchangerPointsUseCase echange;

    @Autowired
    CalculerCashbackUseCase cashback;

    @Autowired
    GererParrainageUseCase parrainage;

    @Autowired
    GererOffreBienvenueUseCase bienvenue;

    @Autowired
    GetFideliteChauffeurUseCase vueChauffeur;

    @Autowired
    TraiterOutboxYangoUseCase outbox;

    @Autowired
    PointsRepository points;

    @Autowired
    JournalComptableService journal;

    @Autowired
    ExecuteurTransactionnel transaction;

    private static String definition(String conditions, String recompense, Long budget, boolean cumulable) {
        return """
                {"type": "BONUS_OBJECTIF", "cible": {"tous": true},
                 "periode": {"debut": "2026-10-01", "recurrence": "HEBDOMADAIRE"},
                 "conditions": [%s], "recompense": %s, "budgetMax": %s, "cumulable": %s, "priorite": 1}
                """.formatted(conditions, recompense, budget, cumulable);
    }

    private static final String COURSES_60 = """
            {"metrique": "COURSES_TERMINEES", "operateur": ">=", "valeur": 60}""";

    private void activite(UUID chauffeur, LocalDate jour, int courses) {
        jdbc.sql("""
                        INSERT INTO activite_journaliere (chauffeur_id, date, nb_courses_terminees, heures_connexion)
                        VALUES (:c, :d, :n, 8) ON CONFLICT (chauffeur_id, date)
                        DO UPDATE SET nb_courses_terminees = EXCLUDED.nb_courses_terminees
                        """)
                .param("c", chauffeur).param("d", Date.valueOf(jour)).param("n", courses).update();
    }

    private Recompense recompenseDe(UUID chauffeur) {
        List<Recompense> liste = recompenses.rechercher(null, chauffeur);
        assertThat(liste).hasSize(1);
        return liste.getFirst();
    }

    private long budgetConsomme(UUID regle) {
        return jdbc.sql("SELECT budget_consomme FROM regle_promotion WHERE id = :id").param("id", regle)
                .query(Long.class).single();
    }

    // ------------------------------------------------------------------ règles et budget

    @Test
    void scenario8_leBudgetNEstJamaisDepasseMemeEnConcurrence() throws Exception {
        RegleCampagne regle = promotions.creer("BUDGET-SERRE", "Objectif 60 courses",
                definition(COURSES_60, "{\"type\": \"MONTANT\", \"valeur\": 2000}", 2000L, true), "admin");
        List<UUID> chauffeurs = List.of(Donnees.chauffeur(jdbc, "BRONZE"), Donnees.chauffeur(jdbc, "BRONZE"),
                Donnees.chauffeur(jdbc, "BRONZE"));

        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            List<Callable<Recompense>> taches = new ArrayList<>();
            for (UUID c : chauffeurs) {
                taches.add(() -> transaction.executer(() -> evaluation.attribuer(regle, SEMAINE_45, c,
                        new Gain(2000, 0))));
            }
            List<Recompense> resultats = new ArrayList<>();
            for (Future<Recompense> f : pool.invokeAll(taches)) {
                resultats.add(f.get());
            }
            assertThat(resultats.stream().filter(Objects::nonNull)).hasSize(1);
        } finally {
            pool.shutdown();
        }
        assertThat(budgetConsomme(regle.id())).isEqualTo(2000);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM recompense").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void evaluationHebdomadaireUneSeuleFoisParPeriodeEtSousBudget() {
        RegleCampagne regle = promotions.creer("SEMAINE-60", "60 courses dans la semaine",
                definition(COURSES_60, "{\"type\": \"MONTANT\", \"valeur\": 1500}", 3000L, true), "admin");
        UUID a = Donnees.chauffeur(jdbc, "BRONZE");
        UUID b = Donnees.chauffeur(jdbc, "ARGENT");
        UUID c = Donnees.chauffeur(jdbc, "OR");
        UUID insuffisant = Donnees.chauffeur(jdbc, "BRONZE");
        for (UUID ch : List.of(a, b, c)) {
            activite(ch, LUNDI, 30);
            activite(ch, LUNDI.plusDays(3), 30);
        }
        activite(insuffisant, LUNDI, 59);

        int attribuees = evaluation.evaluer(regle, SEMAINE_45, LocalDate.of(2026, 11, 11));
        int rejouees = evaluation.evaluer(regle, SEMAINE_45, LocalDate.of(2026, 11, 11));

        assertThat(attribuees).isEqualTo(2);
        assertThat(rejouees).isZero();
        assertThat(budgetConsomme(regle.id())).isEqualTo(3000);
        assertThat(recompenses.rechercher(null, insuffisant)).isEmpty();
        assertThat(jdbc.sql("SELECT attribuees FROM evaluation_promotion WHERE regle_id = :r").param("r", regle.id())
                .query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void definitionNonConformeAuSchemaRefusee() {
        assertThatThrownBy(() -> promotions.creer("MAUVAISE", "Règle cassée", """
                {"type": "BONUS_OBJECTIF", "cible": {"tous": true},
                 "periode": {"debut": "2026-11-01", "recurrence": "ANNUELLE"},
                 "conditions": [{"metrique": "COURSES_TERMINEES", "operateur": ">", "valeur": 10}]}
                """, "admin"))
                .isInstanceOf(ExceptionMetier.class)
                .hasMessageContaining("Règle non conforme")
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("REGLE_INVALIDE");
        assertThatThrownBy(() -> promotions.creer("ENTRE-SANS-MAX", "Intervalle", definition("""
                {"metrique": "COURSES_TERMINEES", "operateur": "entre", "valeur": 10}""",
                "{\"type\": \"POINTS\", \"valeur\": 50}", null, true), "admin"))
                .isInstanceOf(ExceptionMetier.class);
        assertThat(promotions.lister()).isEmpty();
    }

    @Test
    void promotionNonCumulableExclutLesAutresSurLaPeriode() {
        RegleCampagne exclusive = promotions.creer("EXCLUSIVE", "Exclusive",
                definition(COURSES_60, "{\"type\": \"MONTANT\", \"valeur\": 1000}", null, false), "admin");
        RegleCampagne autre = promotions.creer("AUTRE", "Autre",
                definition(COURSES_60, "{\"type\": \"POINTS\", \"valeur\": 100}", null, true), "admin");
        UUID ch = Donnees.chauffeur(jdbc, "BRONZE");
        activite(ch, LUNDI, 70);

        assertThat(evaluation.evaluer(exclusive, SEMAINE_45, LocalDate.of(2026, 11, 11))).isEqualTo(1);
        assertThat(evaluation.evaluer(autre, SEMAINE_45, LocalDate.of(2026, 11, 11))).isZero();
    }

    // ------------------------------------------------------------------ versement et validation

    @Test
    void recompenseSousLeSeuilVerseeSurLeSoldeYangoPuisComptabilisee() {
        RegleCampagne regle = promotions.creer("PRIME-1000", "Prime 1000",
                definition(COURSES_60, "{\"type\": \"MONTANT\", \"valeur\": 1000}", 10_000L, true), "admin");
        UUID ch = Donnees.chauffeur(jdbc, "BRONZE");
        activite(ch, LUNDI, 65);
        long promotionsAvant = journal.solde(Comptes.PROMOTIONS);
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-prime", 1, "success"));

        evaluation.evaluer(regle, SEMAINE_45, LocalDate.of(2026, 11, 11));
        assertThat(recompenseDe(ch).statut()).isEqualTo(StatutRecompense.VERSEMENT_EN_COURS);
        outbox.envoyerOperationsEnAttente();

        await().atMost(Duration.ofSeconds(10)).until(() -> recompenseDe(ch).statut() == StatutRecompense.VERSEE);
        assertThat(journal.solde(Comptes.PROMOTIONS) - promotionsAvant).isEqualTo(1000);
        YANGO.verify(postRequestedFor(urlPathEqualTo(StubsYango.TRANSACTIONS_V3))
                .withRequestBody(matchingJsonPath("$.data.kind", equalTo("bonus")))
                .withRequestBody(matchingJsonPath("$.contractor_profile_id", equalTo(Donnees.yangoId(jdbc, ch)))));
    }

    @Test
    void recompenseAuDelaDuSeuilAttendUneValidationEtLeRefusRendLeBudget() {
        RegleCampagne regle = promotions.creer("PRIME-8000", "Grosse prime",
                definition(COURSES_60, "{\"type\": \"MONTANT\", \"valeur\": 8000}", 20_000L, true), "admin");
        UUID ch = Donnees.chauffeur(jdbc, "OR");
        activite(ch, LUNDI, 80);

        evaluation.evaluer(regle, SEMAINE_45, LocalDate.of(2026, 11, 11));
        Recompense r = recompenseDe(ch);
        assertThat(r.statut()).isEqualTo(StatutRecompense.EN_ATTENTE);
        assertThat(budgetConsomme(regle.id())).isEqualTo(8000);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM notification WHERE gabarit = 'RECOMPENSE_A_VALIDER'")
                .query(Integer.class).single()).isPositive();

        assertThatThrownBy(() -> recompenses.decider(r.id(), false, " ", "gestionnaire"))
                .isInstanceOf(ExceptionMetier.class);
        assertThat(recompenses.decider(r.id(), false, "Courses suspectes", "gestionnaire").statut())
                .isEqualTo(StatutRecompense.REFUSEE);
        assertThat(budgetConsomme(regle.id())).isZero();
        assertThatThrownBy(() -> recompenses.decider(r.id(), true, null, "gestionnaire"))
                .isInstanceOf(ExceptionMetier.class);
    }

    @Test
    void versementRefuseParYangoPasseEnEchecEtLibereLeBudget() {
        RegleCampagne regle = promotions.creer("PRIME-REFUS", "Prime refusée",
                definition(COURSES_60, "{\"type\": \"MONTANT\", \"valeur\": 2000}", 5000L, true), "admin");
        UUID ch = Donnees.chauffeur(jdbc, "BRONZE");
        activite(ch, LUNDI, 60);
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-refus", 1, "fail"));

        evaluation.evaluer(regle, SEMAINE_45, LocalDate.of(2026, 11, 11));
        outbox.envoyerOperationsEnAttente();

        await().atMost(Duration.ofSeconds(10)).until(() -> recompenseDe(ch).statut() == StatutRecompense.ECHEC);
        assertThat(budgetConsomme(regle.id())).isZero();
    }

    // ------------------------------------------------------------------ points, échange, cashback

    @Test
    void pointsParCourseSelonLeNiveauEtRemboursementALHeure() {
        UUID argent = Donnees.chauffeur(jdbc, "ARGENT");
        LocalDate jour = LocalDate.of(2026, 11, 10);
        activite(argent, jour, 10);

        assertThat(crediterPoints.executer(jour)).isEqualTo(1);
        assertThat(crediterPoints.executer(jour)).isZero();
        assertThat(points.solde(argent)).isEqualTo(12);

        UUID avance = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO avance (id, chauffeur_id, montant, statut, niveau, demandee_par)
                        VALUES (:id, :c, 5000, 'SOLDEE', 'ARGENT', 'test')
                        """).param("id", avance).param("c", argent).update();
        Instant echeance = jour.atTime(18, 0).atZone(ABIDJAN).toInstant();
        jdbc.sql("""
                        INSERT INTO echeance (id, avance_id, rang, montant, montant_rembourse, date_echeance, statut, soldee_le)
                        VALUES (:id, :a, 1, 5000, 5000, :due, 'SOLDEE', :solde)
                        """).param("id", UUID.randomUUID()).param("a", avance).param("due", Timestamp.from(echeance))
                .param("solde", Timestamp.from(echeance.minus(Duration.ofHours(3)))).update();

        crediterPoints.executer(jour);
        assertThat(points.solde(argent)).isEqualTo(32);
    }

    @Test
    void echangeDePointsContreDuCreditYango() {
        UUID ch = Donnees.chauffeur(jdbc, "BRONZE");
        points.enregistrer(ch, 499, "Test", "test-" + ch);
        assertThatThrownBy(() -> echange.executer(ch, 1))
                .isInstanceOf(ExceptionMetier.class).hasMessageContaining("499");

        points.enregistrer(ch, 101, "Test", "test-bis-" + ch);
        Recompense r = echange.executer(ch, 1);

        assertThat(r.montant()).isEqualTo(2500);
        assertThat(r.statut()).isEqualTo(StatutRecompense.VERSEMENT_EN_COURS);
        assertThat(points.solde(ch)).isEqualTo(100);
        assertThat(jdbc.sql("SELECT montant FROM operation_yango WHERE type = 'BONUS' AND chauffeur_id = :c")
                .param("c", ch).query(Long.class).single()).isEqualTo(2500);
    }

    @Test
    void cashbackDeDeuxPourCentPlafonne() {
        assertThat(CalculerCashbackUseCase.montant(20_000, new java.math.BigDecimal("0.02"), 1000)).isEqualTo(400);
        UUID gros = Donnees.chauffeur(jdbc, "OR");
        UUID petit = Donnees.chauffeur(jdbc, "BRONZE");
        YearMonth octobre = YearMonth.of(2026, 10);
        Timestamp le15 = Timestamp.from(octobre.atDay(15).atStartOfDay(ABIDJAN).toInstant());
        for (var r : List.of(new Object[] {gros, 80_000}, new Object[] {petit, 20_000})) {
            jdbc.sql("""
                            INSERT INTO remboursement (id, chauffeur_id, montant, canal, encaisse_par, date)
                            VALUES (:id, :c, :m, 'ESPECES', 'caisse', :d)
                            """).param("id", UUID.randomUUID()).param("c", r[0]).param("m", r[1]).param("d", le15)
                    .update();
        }

        assertThat(cashback.executer(octobre)).isEqualTo(2);
        assertThat(cashback.executer(octobre)).isZero();
        assertThat(recompenseDe(gros).montant()).isEqualTo(1000);
        assertThat(recompenseDe(petit).montant()).isEqualTo(400);
    }

    // ------------------------------------------------------------------ parrainage

    @Test
    void primeDeParrainageVerseeEnReferalQuandLeFilleulAtteintSonObjectif() {
        UUID parrain = Donnees.chauffeur(jdbc, "OR");
        UUID filleul = Donnees.chauffeur(jdbc, "BRONZE");
        LocalDate inscription = LocalDate.now(ABIDJAN).minusDays(20);
        jdbc.sql("UPDATE chauffeur SET date_inscription = :d WHERE id = :f")
                .param("d", Timestamp.from(inscription.atStartOfDay(ABIDJAN).toInstant())).param("f", filleul).update();

        assertThatThrownBy(() -> parrainage.definirParrain(filleul, "ZZZZZZZZ", "gestionnaire"))
                .isInstanceOf(ExceptionMetier.class);
        parrainage.definirParrain(filleul, GererParrainageUseCase.code(parrain).toLowerCase(), "gestionnaire");
        assertThatThrownBy(() -> parrainage.definirParrain(filleul, GererParrainageUseCase.code(parrain), "g"))
                .isInstanceOf(ExceptionMetier.class);

        activite(filleul, inscription.plusDays(2), 30);
        assertThat(parrainage.detecter()).isZero();
        activite(filleul, inscription.plusDays(5), 20);
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-referal", 1, "success"));

        assertThat(parrainage.detecter()).isEqualTo(1);
        assertThat(parrainage.detecter()).isZero();
        outbox.envoyerOperationsEnAttente();

        await().atMost(Duration.ofSeconds(10)).until(() -> recompenseDe(parrain).statut() == StatutRecompense.VERSEE);
        YANGO.verify(postRequestedFor(urlPathEqualTo(StubsYango.TRANSACTIONS_V3))
                .withRequestBody(matchingJsonPath("$.data.kind", equalTo("referal")))
                .withRequestBody(matchingJsonPath("$.data.parent_driver_id", equalTo(Donnees.yangoId(jdbc, parrain))))
                .withRequestBody(matchingJsonPath("$.data.child_driver_id", equalTo(Donnees.yangoId(jdbc, filleul)))));
        assertThat(vueChauffeur.executer(parrain).filleuls()).isEqualTo(1);
    }

    // ------------------------------------------------------------------ niveaux et règles de travail

    @Test
    void classementMensuelChangeLeNiveauEtLaRegleDeTravail() {
        YearMonth octobre = YearMonth.of(2026, 10);
        UUID monte = Donnees.chauffeur(jdbc, "BRONZE");
        UUID retard = Donnees.chauffeur(jdbc, "OR");
        activite(monte, octobre.atDay(5), 90);
        activite(monte, octobre.atDay(20), 70);
        activite(retard, octobre.atDay(5), 160);
        UUID avance = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO avance (id, chauffeur_id, montant, statut, niveau, demandee_par)
                        VALUES (:id, :c, 5000, 'EN_RETARD', 'OR', 'test')
                        """).param("id", avance).param("c", retard).update();
        jdbc.sql("""
                        INSERT INTO echeance (id, avance_id, rang, montant, date_echeance, statut)
                        VALUES (:id, :a, 1, 5000, :due, 'EN_RETARD')
                        """).param("id", UUID.randomUUID()).param("a", avance)
                .param("due", Timestamp.from(octobre.atDay(10).atStartOfDay(ABIDJAN).toInstant())).update();
        jdbc.sql("UPDATE niveau_fidelite SET work_rule_id = 'regle-or' WHERE code = 'OR'").update();
        try {
            String yangoId = Donnees.yangoId(jdbc, monte);
            YANGO.stubFor(get(urlPathEqualTo(PROFIL)).withQueryParam("contractor_profile_id", equalTo(yangoId))
                    .willReturn(okJson("""
                            {"account": {"balance_limit": "0", "work_rule_id": "regle-standard",
                                         "payment_service_id": "ps-1", "block_orders_on_balance_below_limit": false},
                             "order_provider": {"partner": true, "platform": true},
                             "person": {"full_name": {"first_name": "Awa", "last_name": "Koné"}},
                             "profile": {"hire_date": "2026-01-15", "work_status": "working"}}
                            """)));
            YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(okJson("{}")));

            assertThat(niveaux.executer(octobre)).isEqualTo(2);
            assertThat(niveaux.executer(octobre)).isZero();
            assertThat(niveau(monte)).isEqualTo("OR");
            assertThat(niveau(retard)).isEqualTo("ARGENT");

            outbox.envoyerOperationsEnAttente();
            await().atMost(Duration.ofSeconds(10)).until(() -> "regle-or".equals(jdbc.sql(
                    "SELECT work_rule_id FROM chauffeur WHERE id = :c").param("c", monte).query(String.class).single()));
            YANGO.verify(putRequestedFor(urlPathEqualTo(PROFIL))
                    .withQueryParam("contractor_profile_id", equalTo(yangoId))
                    .withHeader("X-Park-ID", equalTo("parc-test"))
                    .withRequestBody(matchingJsonPath("$.account.work_rule_id", equalTo("regle-or")))
                    .withRequestBody(matchingJsonPath("$.account.payment_service_id", equalTo("ps-1"))));
        } finally {
            jdbc.sql("UPDATE niveau_fidelite SET work_rule_id = NULL WHERE code = 'OR'").update();
        }
    }

    @Test
    void finDOffreDeBienvenueRetablitLaRegleDuNiveau() {
        UUID ch = Donnees.chauffeur(jdbc, "BRONZE");
        String yangoId = Donnees.yangoId(jdbc, ch);
        jdbc.sql("UPDATE niveau_fidelite SET work_rule_id = 'regle-bronze' WHERE code = 'BRONZE'").update();
        try {
            jdbc.sql("""
                            INSERT INTO offre_bienvenue (chauffeur_id, work_rule_id, debut, fin, statut)
                            VALUES (:c, 'regle-bienvenue', now() - interval '31 days', now() - interval '1 day', 'ACTIVE')
                            """).param("c", ch).update();
            YANGO.stubFor(get(urlPathEqualTo(PROFIL)).willReturn(okJson("""
                    {"account": {"balance_limit": "0", "work_rule_id": "regle-bienvenue"},
                     "profile": {"hire_date": "2026-10-01", "work_status": "working"}}
                    """)));
            YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(okJson("{}")));

            assertThat(bienvenue.retournerOffresEchues()).isEqualTo(1);
            assertThat(bienvenue.retournerOffresEchues()).isZero();
            outbox.envoyerOperationsEnAttente();

            await().atMost(Duration.ofSeconds(10)).until(() -> "TERMINEE".equals(jdbc.sql(
                    "SELECT statut FROM offre_bienvenue WHERE chauffeur_id = :c").param("c", ch)
                    .query(String.class).single()));
            YANGO.verify(putRequestedFor(urlPathEqualTo(PROFIL)).withQueryParam("contractor_profile_id", equalTo(yangoId))
                    .withRequestBody(matchingJsonPath("$.account.work_rule_id", equalTo("regle-bronze"))));
        } finally {
            jdbc.sql("UPDATE niveau_fidelite SET work_rule_id = NULL WHERE code = 'BRONZE'").update();
        }
    }

    @Test
    void vueFideliteDuChauffeur() {
        promotions.creer("VUE-MOIS", "Objectif du mois", """
                {"type": "BONUS_OBJECTIF", "cible": {"tous": false, "niveaux": ["ARGENT"]},
                 "periode": {"debut": "2026-01-01", "recurrence": "MENSUELLE"},
                 "conditions": [{"metrique": "COURSES_TERMINEES", "operateur": ">=", "valeur": 100}],
                 "recompense": {"type": "MONTANT", "valeur": 5000}}
                """, "admin");
        UUID ch = Donnees.chauffeur(jdbc, "ARGENT");
        activite(ch, LocalDate.now(ABIDJAN), 12);
        points.enregistrer(ch, 40, "Test", "vue-" + ch);

        var vue = vueChauffeur.executer(ch);

        assertThat(vue.niveau()).isEqualTo("ARGENT");
        assertThat(vue.niveauSuivant()).isEqualTo("OR");
        assertThat(vue.seuilNiveauSuivant()).isEqualTo(150);
        assertThat(vue.coursesDuMois()).isEqualTo(12);
        assertThat(vue.points()).isEqualTo(40);
        assertThat(vue.promotions()).singleElement().satisfies(p -> {
            assertThat(p.progression()).isEqualTo(12);
            assertThat(p.objectif()).isEqualTo(100);
            assertThat(p.recompense()).isEqualTo(5000);
        });
        assertThat(vue.codeParrainage()).hasSize(8);
    }

    private String niveau(UUID chauffeur) {
        return jdbc.sql("SELECT niveau FROM chauffeur WHERE id = :c").param("c", chauffeur).query(String.class).single();
    }
}
