package ci.tmk.partenaire.support;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base des tests d'intégration : PostgreSQL (Testcontainers) et Fleet API simulée par WireMock.
 * La vraie Fleet API n'est jamais appelée en test (section 13).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class TestIntegration {

    protected static final WireMockServer YANGO = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        YANGO.start();
    }

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    private CircuitBreakerRegistry disjoncteurs;

    @DynamicPropertySource
    static void proprietesYango(DynamicPropertyRegistry registre) {
        registre.add("yango.base-url", YANGO::baseUrl);
        // Keycloak et WhatsApp Cloud API simulés par le même WireMock (chemins distincts).
        registre.add("app.keycloak.auth-server-url", YANGO::baseUrl);
        registre.add("app.whatsapp.api-url", YANGO::baseUrl);
    }

    @BeforeEach
    void reinitialiserYango() {
        YANGO.resetAll();
        disjoncteurs.circuitBreaker("yango").reset();
        // Le journal est immuable (trigger) : seules les tables mutables sont nettoyées entre les tests.
        jdbc.sql("TRUNCATE operation_yango, sync_etat, demande_vehicule, vehicule, vehicule_parc, changement_vehicule, tentative_connexion, appareil_connu, demande_connexion, session_appareil, changement_numero, numero_ferme, telephone_remplace, audit_log, regle_travail_yango, "
                + "categorie_transaction_yango, event_publication, imputation, remboursement, retenue, relance, "
                + "echeance, avance, notification, appareil, course_yango, transaction_yango, activite_journaliere, "
                + "commission_prospecteur, releve_prospecteur, document_inscription, inscription_prospect, "
                + "historique_niveau, evaluation_promotion, recompense, regle_promotion, mouvement_points, "
                + "offre_bienvenue, code_otp, compte_mobile")
                .update();
        jdbc.sql("DELETE FROM chauffeur").update();
        jdbc.sql("DELETE FROM prospecteur").update();
    }
}
