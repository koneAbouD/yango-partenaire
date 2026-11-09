package ci.tmk.partenaire.support;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

/** Jeux de données de test. */
public final class Donnees {

    private Donnees() {
    }

    public static UUID chauffeur(JdbcClient jdbc, String niveau) {
        return chauffeur(jdbc, niveau, "drv-" + UUID.randomUUID().toString().substring(0, 8), false);
    }

    public static UUID chauffeur(JdbcClient jdbc, String niveau, String yangoDriverId, boolean retenue) {
        String telephone = "+22507" + String.format("%08d", Math.abs(yangoDriverId.hashCode()) % 100_000_000);
        return jdbc.sql("""
                        INSERT INTO chauffeur (yango_driver_id, nom, prenom, telephone, niveau, work_status_yango,
                            work_status_depuis, retenue_autorisee)
                        VALUES (:yango, 'Koné', 'Awa', :tel, :niveau, 'working', now(), :retenue)
                        RETURNING id
                        """)
                .param("yango", yangoDriverId).param("tel", telephone).param("niveau", niveau)
                .param("retenue", retenue)
                .query(UUID.class).single();
    }

    public static String telephone(JdbcClient jdbc, UUID chauffeurId) {
        return jdbc.sql("SELECT telephone FROM chauffeur WHERE id = :id").param("id", chauffeurId)
                .query(String.class).single();
    }

    public static String yangoId(JdbcClient jdbc, UUID chauffeurId) {
        return jdbc.sql("SELECT yango_driver_id FROM chauffeur WHERE id = :id").param("id", chauffeurId)
                .query(String.class).single();
    }
}
