package ci.tmk.partenaire.application.usecases.prospection;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.domain.prospection.Releve;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.TypeCommission;
import ci.tmk.partenaire.application.domain.prospection.TypeDocument;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.JetonIdempotence;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.usecases.yango.TraiterOutboxYangoUseCase;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

class ProspectionIT extends TestIntegration {

    private static final String CREATION_PROFIL = "/v2/parks/contractors/driver-profile";
    private static final BigDecimal LAT = new BigDecimal("5.348000");
    private static final BigDecimal LON = new BigDecimal("-4.028000");

    @Autowired
    GererProspecteursUseCase prospecteurs;

    @Autowired
    InscrireChauffeurUseCase inscrire;

    @Autowired
    GererDocumentsInscriptionUseCase documents;

    @Autowired
    GetInscriptionsUseCase lecture;

    @Autowired
    ValiderInscriptionUseCase validation;

    @Autowired
    DeclarerFraudeUseCase fraude;

    @Autowired
    CalculerCommissionsUseCase calcul;

    @Autowired
    GererRelevesUseCase releves;

    @Autowired
    GetGainsProspecteurUseCase gains;

    @Autowired
    TraiterOutboxYangoUseCase outbox;

    @Autowired
    JournalComptableService journal;

    @Value("${prospection.repertoire-documents}")
    String repertoireDocuments;

    private int sequence = 0;

    // ------------------------------------------------------------------ outils

    private Prospecteur prospecteur() {
        return prospecteurs.creer("Kouadio Prospecteur", String.format("07%08d", (int) (Math.random() * 1e8)),
                "INDEPENDANT", null, "admin");
    }

    private NouvelleInscription dossier(String telephone, String permis, String piece) {
        sequence++;
        return new NouvelleInscription(UUID.randomUUID(), "Awa", "Koné " + sequence, telephone, permis, piece, "civ",
                LocalDate.of(2020, 1, 15), LocalDate.now().plusYears(3), LocalDate.of(1990, 5, 2), null,
                LAT.add(BigDecimal.valueOf(sequence)), LON, "appareil-" + sequence, Instant.now().minusSeconds(60), null);
    }

    private NouvelleInscription dossier() {
        return dossier(String.format("05%08d", (int) (Math.random() * 1e8)), "CI-" + UUID.randomUUID().toString().substring(0, 8),
                "CNI-" + UUID.randomUUID().toString().substring(0, 8));
    }

    private void documentsComplets(UUID prospecteurId, UUID inscriptionId) {
        for (TypeDocument type : TypeDocument.OBLIGATOIRES) {
            documents.ajouter(prospecteurId, inscriptionId, type, ("photo " + type).getBytes(), "image/jpeg", LAT, LON,
                    Instant.now());
        }
    }

    /** Dossier complet, validé, profil créé chez Yango : renvoie l'inscription CREEE. */
    private InscriptionProspect chauffeurCree(Prospecteur p, String yangoId) {
        InscriptionProspect i = inscrire.executer(p.id(), dossier());
        documentsComplets(p.id(), i.id());
        YANGO.stubFor(post(urlPathEqualTo(CREATION_PROFIL))
                .willReturn(okJson("{\"contractor_profile_id\": \"" + yangoId + "\"}")));
        validation.valider(i.id(), "gestionnaire.a");
        outbox.envoyerOperationsEnAttente();
        await().atMost(Duration.ofSeconds(10)).until(() -> lecture.parId(i.id()).statut() == StatutInscription.CREEE);
        return lecture.parId(i.id());
    }

    private void courses(UUID chauffeurId, LocalDate jour, int nombre, long marge) {
        jdbc.sql("""
                        INSERT INTO activite_journaliere (chauffeur_id, date, nb_courses_terminees, marge_partenaire)
                        VALUES (:c, :d, :n, :m)
                        ON CONFLICT (chauffeur_id, date) DO UPDATE SET nb_courses_terminees = :n, marge_partenaire = :m
                        """)
                .param("c", chauffeurId).param("d", Date.valueOf(jour)).param("n", nombre).param("m", marge).update();
    }

    private void creeLe(UUID inscriptionId, LocalDate jour) {
        jdbc.sql("UPDATE inscription_prospect SET profil_cree_le = :le WHERE id = :id")
                .param("le", java.sql.Timestamp.from(jour.atTime(10, 0).atZone(ZoneId.of("Africa/Abidjan")).toInstant()))
                .param("id", inscriptionId).update();
    }

    // ------------------------------------------------------------------ inscription

    @Test
    void inscriptionChiffreeIdempotenteEtSansDoublon() {
        Prospecteur p = prospecteur();
        NouvelleInscription d = dossier("07 01 02 03 04", "CI 123 456", "C0011223");

        InscriptionProspect i = inscrire.executer(p.id(), d);

        assertThat(i.statut()).isEqualTo(StatutInscription.SOUMISE);
        assertThat(i.telephoneMasque()).isEqualTo("••••••••••0304");
        assertThat(jdbc.sql("SELECT telephone_chiffre FROM inscription_prospect WHERE id = :id").param("id", i.id())
                .query(String.class).single()).doesNotContain("0701020304");
        assertThat(lecture.identite(i.id(), "gestionnaire.a").numeroPermis()).isEqualTo("CI123456");
        assertThat(inscrire.executer(p.id(), d).id()).as("renvoi hors ligne idempotent").isEqualTo(i.id());

        // Même permis saisi autrement, par un autre prospecteur : doublon reconnu par empreinte.
        assertThatThrownBy(() -> inscrire.executer(prospecteur().id(), dossier("0505050505", "ci-123456", "AUTRE")))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("DOUBLON_INSCRIPTION"));
    }

    @Test
    void chauffeurDejaDansLeParcEtPermisExpireRefuses() {
        Prospecteur p = prospecteur();
        jdbc.sql("INSERT INTO chauffeur (yango_driver_id, nom, telephone) VALUES ('drv-parc', 'Parc', '+2250707070707')")
                .update();

        assertThatThrownBy(() -> inscrire.executer(p.id(), dossier("0707070707", "P1", "C1")))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("DOUBLON_PARC"));
        NouvelleInscription expire = new NouvelleInscription(UUID.randomUUID(), "A", "B", "0101010101", "P2", "C2",
                "civ", LocalDate.of(2010, 1, 1), LocalDate.of(2020, 1, 1), null, null, LAT, LON, "x", Instant.now(), null);
        assertThatThrownBy(() -> inscrire.executer(p.id(), expire))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("PERMIS_EXPIRE"));
    }

    @Test
    void signauxAntiFraude() {
        Prospecteur p = prospecteur();
        Prospecteur autre = prospecteur();
        NouvelleInscription premier = dossier();
        inscrire.executer(autre.id(), premier);
        for (int k = 0; k < 5; k++) {
            inscrire.executer(p.id(), dossier());
        }
        NouvelleInscription suspect = new NouvelleInscription(UUID.randomUUID(), "X", "Y", "0102030405", "PX", "CX",
                "civ", LocalDate.of(2020, 1, 1), LocalDate.now().plusYears(1), null, null, premier.latitude(),
                premier.longitude(), premier.appareilId(), Instant.now(), null);

        InscriptionProspect i = inscrire.executer(p.id(), suspect);

        assertThat(i.signauxFraude()).contains("RAFALE", "APPAREIL_PARTAGE");
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = 'INSCRIPTION_SUSPECTE'")
                .query(Long.class).single()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void documentsChiffresAuReposEtObligatoiresPourValider() throws Exception {
        Prospecteur p = prospecteur();
        InscriptionProspect i = inscrire.executer(p.id(), dossier());

        assertThatThrownBy(() -> validation.valider(i.id(), "gestionnaire.a"))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("DOCUMENTS_MANQUANTS"));
        assertThatThrownBy(() -> documents.ajouter(p.id(), i.id(), TypeDocument.PERMIS, new byte[]{1}, "application/pdf",
                LAT, LON, Instant.now())).isInstanceOf(ExceptionMetier.class);
        assertThatThrownBy(() -> documents.ajouter(prospecteur().id(), i.id(), TypeDocument.PERMIS, new byte[]{1},
                "image/jpeg", LAT, LON, Instant.now())).as("dossier d'un autre prospecteur")
                .isInstanceOf(ExceptionMetier.class);

        var document = documents.ajouter(p.id(), i.id(), TypeDocument.PERMIS, "photo du permis".getBytes(),
                "image/jpeg", LAT, LON, Instant.now());

        byte[] surDisque = Files.readAllBytes(Path.of(repertoireDocuments).resolve(document.cleStockage()));
        assertThat(new String(surDisque)).doesNotContain("photo du permis");
        assertThat(documents.lire(i.id(), document.id(), "gestionnaire.a").octets()).isEqualTo("photo du permis".getBytes());
    }

    // ------------------------------------------------------------------ validation et profil Yango

    @Test
    void validationCreeLeProfilYangoEtLaFicheChauffeur() {
        Prospecteur p = prospecteur();

        InscriptionProspect cree = chauffeurCree(p, "drv-prospect-1");

        assertThat(cree.chauffeurId()).isNotNull();
        assertThat(jdbc.sql("SELECT prospecteur_id FROM chauffeur WHERE yango_driver_id = 'drv-prospect-1'")
                .query(UUID.class).single()).isEqualTo(p.id());
        // L'outbox ne conserve aucune donnée personnelle : seul l'identifiant de l'inscription.
        assertThat(jdbc.sql("SELECT payload::text FROM operation_yango WHERE type = 'CREATION_PROFIL'")
                .query(String.class).single()).contains(cree.id().toString()).doesNotContain("+225");
        // Un nouvel essai réseau peut renvoyer la requête, toujours avec le même jeton : Yango ne crée qu'un profil.
        var jetons = YANGO.findAll(postRequestedFor(urlPathEqualTo(CREATION_PROFIL))).stream()
                .map(r -> r.getHeader("X-Idempotency-Token")).distinct().toList();
        assertThat(jetons).containsExactly(
                JetonIdempotence.pour(TypeOperationYango.CREATION_PROFIL, cree.id().toString(), 0));
    }

    @Test
    void sansPieceNiPhotoDuChauffeurLeVehiculeApporteEstCreePuisLie() {
        Prospecteur p = prospecteur();
        NouvelleInscription d = dossier(String.format("05%08d", (int) (Math.random() * 1e8)), "PV-" + UUID.randomUUID().toString().substring(0, 8), null)
                .avecVehicule(new VehiculeACreer(" Toyota ", "Corolla", 2018, CouleurVehicule.BLANC, "1234 ab-01",
                        BoiteVitesses.AUTOMATIQUE));
        InscriptionProspect i = inscrire.executer(p.id(), d);
        // Le permis seul suffit : ni numéro de pièce ni photo du chauffeur (ADR 0019).
        documents.ajouter(p.id(), i.id(), TypeDocument.PERMIS, "permis".getBytes(), "image/jpeg", LAT, LON,
                Instant.now());
        assertThat(i.vehicule().immatriculation()).isEqualTo("1234AB01");
        assertThat(i.vehicule().marque()).isEqualTo("Toyota");

        YANGO.stubFor(post(urlPathEqualTo(CREATION_PROFIL))
                .willReturn(okJson("{\"contractor_profile_id\": \"drv-avec-vehicule\"}")));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules())));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.CREATION_VEHICULE))
                .willReturn(okJson("{\"vehicle_id\": \"car-apporte\"}")));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
        validation.valider(i.id(), "gestionnaire.a");
        outbox.envoyerOperationsEnAttente();
        await().atMost(Duration.ofSeconds(10)).until(() -> lecture.parId(i.id()).statut() == StatutInscription.CREEE);
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            outbox.envoyerOperationsEnAttente();
            return "car-apporte".equals(lecture.parId(i.id()).vehiculeYangoCarId());
        });

        var creation = YANGO.findAll(postRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE))).getFirst();
        assertThat(creation.getHeader("X-Idempotency-Token"))
                .isEqualTo(JetonIdempotence.pour(TypeOperationYango.CREATION_VEHICULE, i.id().toString(), 0));
        assertThat(creation.getBodyAsString()).contains("\"licence_plate_number\":\"1234AB01\"", "\"brand\":\"Toyota\"",
                "\"year\":2018", "\"transmission\":\"automatic\"", "Белый");
        YANGO.verify(putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("driver_profile_id", equalTo("drv-avec-vehicule"))
                .withQueryParam("car_id", equalTo("car-apporte")));
        UUID chauffeur = lecture.parId(i.id()).chauffeurId();
        assertThat(jdbc.sql("SELECT yango_car_id || ' ' || immatriculation FROM vehicule WHERE chauffeur_id = :c")
                .param("c", chauffeur).query(String.class).list()).containsExactly("car-apporte 1234AB01");
    }

    @Test
    void vehiculeDejaDansLeParcEstReprisSansCreation() {
        Prospecteur p = prospecteur();
        NouvelleInscription d = dossier().avecVehicule(new VehiculeACreer("Kia", "Rio", 2020, CouleurVehicule.GRIS,
                "5555CI01", BoiteVitesses.MANUELLE));
        InscriptionProspect i = inscrire.executer(p.id(), d);
        documentsComplets(p.id(), i.id());
        YANGO.stubFor(post(urlPathEqualTo(CREATION_PROFIL))
                .willReturn(okJson("{\"contractor_profile_id\": \"drv-vehicule-existant\"}")));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules(
                StubsYango.vehicule("car-existante", "5555 CI 01", "Kia", "Rio", "no_driver")))));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
        validation.valider(i.id(), "gestionnaire.a");
        outbox.envoyerOperationsEnAttente();
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            outbox.envoyerOperationsEnAttente();
            return "car-existante".equals(lecture.parId(i.id()).vehiculeYangoCarId());
        });
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE)));
    }

    @Test
    void vehiculeIncompletOuTropAncienRefuse() {
        Prospecteur p = prospecteur();
        assertThatThrownBy(() -> inscrire.executer(p.id(), dossier().avecVehicule(new VehiculeACreer("Kia", " ", 2020,
                CouleurVehicule.GRIS, "5555CI02", BoiteVitesses.MANUELLE))))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("VEHICULE_INCOMPLET"));
        assertThatThrownBy(() -> inscrire.executer(p.id(), dossier().avecVehicule(new VehiculeACreer("Kia", "Rio", 1975,
                CouleurVehicule.GRIS, "5555CI03", BoiteVitesses.MANUELLE))))
                .isInstanceOfSatisfying(ExceptionMetier.class,
                        e -> assertThat(e.code()).isEqualTo("VEHICULE_ANNEE_INVALIDE"));
        assertThatThrownBy(() -> inscrire.executer(p.id(), dossier().avecVehicule(new VehiculeACreer("Kia", "Rio", 2020,
                CouleurVehicule.GRIS, "12-AB", BoiteVitesses.MANUELLE))))
                .isInstanceOfSatisfying(ExceptionMetier.class, e -> assertThat(e.code()).isEqualTo("PLAQUE_INVALIDE"));
    }

    @Test
    void profilExistantChezYangoPasseEnDoublon() {
        Prospecteur p = prospecteur();
        InscriptionProspect i = inscrire.executer(p.id(), dossier());
        documentsComplets(p.id(), i.id());
        YANGO.stubFor(post(urlPathEqualTo(CREATION_PROFIL)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"code\": \"400\", \"message\": \"Driver with this phone already exists\"}")));

        assertThat(validation.valider(i.id(), "gestionnaire.a").statut()).isEqualTo(StatutInscription.CREATION_EN_COURS);
        outbox.envoyerOperationsEnAttente();

        await().atMost(Duration.ofSeconds(10))
                .until(() -> lecture.parId(i.id()).statut() == StatutInscription.REJETEE_DOUBLON);
        assertThat(lecture.parId(i.id()).erreurYango()).contains("already exists");
    }

    @Test
    void rejetAvecMotif() {
        Prospecteur p = prospecteur();
        InscriptionProspect i = inscrire.executer(p.id(), dossier());

        assertThatThrownBy(() -> validation.rejeter(i.id(), "", "g")).isInstanceOf(ExceptionMetier.class);
        assertThat(validation.rejeter(i.id(), "Photo illisible", "g").statut()).isEqualTo(StatutInscription.REJETEE);
    }

    // ------------------------------------------------------------------ commissions

    @Test
    void activationRetentionRelevePaiementPuisReprisePourFraude() {
        Prospecteur p = prospecteur();
        InscriptionProspect i = chauffeurCree(p, "drv-prospect-2");
        LocalDate creation = LocalDate.of(2026, 9, 3);
        creeLe(i.id(), creation);
        // 10 courses en 4 jours (activation le 6), 60 en 20 jours (rétention le 22) ; marge en octobre.
        for (int jour = 0; jour < 20; jour++) {
            courses(i.chauffeurId(), creation.plusDays(jour), jour < 4 ? 3 : 3, 0);
        }
        courses(i.chauffeurId(), LocalDate.of(2026, 10, 15), 40, 12_000);

        Releve septembre = calcul.executer(YearMonth.of(2026, 9)).getFirst();
        assertThat(septembre.lignes()).extracting(Releve.Commission::type)
                .containsExactlyInAnyOrder(TypeCommission.ACTIVATION, TypeCommission.RETENTION);
        assertThat(septembre.total()).isEqualTo(5_000);
        assertThat(calcul.executer(YearMonth.of(2026, 9)).getFirst().total()).as("recalcul idempotent").isEqualTo(5_000);
        assertThat(jdbc.sql("SELECT count(*) FROM commission_prospecteur").query(Long.class).single()).isEqualTo(2);

        Releve octobre = calcul.executer(YearMonth.of(2026, 10)).getFirst();
        assertThat(octobre.lignes()).singleElement().satisfies(l -> {
            assertThat(l.type()).isEqualTo(TypeCommission.RECURRENTE);
            assertThat(l.montant()).isEqualTo(1_200);
        });

        String caissier = "caissier-" + UUID.randomUUID();
        releves.valider(septembre.id(), "admin.a");
        assertThatThrownBy(() -> releves.valider(septembre.id(), "admin.a")).isInstanceOf(ExceptionMetier.class);
        assertThat(releves.payer(septembre.id(), CanalRemboursement.ESPECES, "reçu P1", caissier).statut()).isEqualTo("PAYE");
        assertThat(journal.solde(Comptes.caisse(caissier))).isEqualTo(-5_000);
        assertThat(calcul.executer(YearMonth.of(2026, 9)).getFirst().statut()).as("relevé payé figé").isEqualTo("PAYE");

        // Scénario 9 : fraude déclarée après paiement → lignes négatives au relevé suivant.
        fraude.executer(i.id(), "Faux permis", "admin.a");
        Releve novembre = calcul.executer(YearMonth.of(2026, 11)).getFirst();
        assertThat(novembre.lignes()).allMatch(l -> l.type() == TypeCommission.REPRISE);
        assertThat(novembre.total()).isEqualTo(-(5_000 + 1_200));
    }

    @Test
    void tableauDeBordDuProspecteur() {
        Prospecteur p = prospecteur();
        InscriptionProspect i = chauffeurCree(p, "drv-prospect-3");
        inscrire.executer(p.id(), dossier());
        LocalDate aujourdhui = LocalDate.now(ZoneId.of("Africa/Abidjan"));
        creeLe(i.id(), aujourdhui.minusDays(2));
        courses(i.chauffeurId(), aujourdhui.minusDays(1), 4, 0);

        var g = gains.executer(p.id());

        assertThat(g.inscrits()).isEqualTo(2);
        assertThat(g.enValidation()).isEqualTo(1);
        assertThat(g.crees()).isEqualTo(1);
        assertThat(g.pipeline()).filteredOn(pr -> pr.inscription().id().equals(i.id())).singleElement()
                .satisfies(pr -> {
                    assertThat(pr.coursesFenetreActivation()).isEqualTo(4);
                    assertThat(pr.seuilActivation()).isEqualTo(10);
                    assertThat(pr.active()).isFalse();
                });
        assertThat(g.prochainPalierA()).isEqualTo(11);
        assertThat(List.of(g.estimationDuMois())).containsExactly(0L);
    }
}
