package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.credit.Echeance;
import ci.tmk.partenaire.application.domain.credit.Remboursement;
import ci.tmk.partenaire.application.domain.credit.StatutEcheance;

/** Conversions communes entre lignes SQL et objets du domaine. */
final class LectureSql {

    private LectureSql() {
    }

    static Instant instant(ResultSet rs, String colonne) throws SQLException {
        Timestamp ts = rs.getTimestamp(colonne);
        return ts == null ? null : ts.toInstant();
    }

    static Timestamp horodatage(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    /** Paramètres SQL : les {@link Instant} deviennent des horodatages. */
    static Map<String, Object> parametres(Map<String, Object> valeurs) {
        Map<String, Object> resultat = new HashMap<>();
        valeurs.forEach((cle, valeur) -> resultat.put(cle, valeur instanceof Instant i ? Timestamp.from(i) : valeur));
        return resultat;
    }

    static Echeance echeance(ResultSet rs, int ligne) throws SQLException {
        return new Echeance(rs.getObject("id", UUID.class), rs.getObject("avance_id", UUID.class), rs.getInt("rang"),
                rs.getLong("montant"), rs.getLong("montant_rembourse"), instant(rs, "date_echeance"),
                StatutEcheance.valueOf(rs.getString("statut")), instant(rs, "soldee_le"));
    }

    static Remboursement remboursement(ResultSet rs, int ligne) throws SQLException {
        return new Remboursement(rs.getObject("id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                rs.getLong("montant"), CanalRemboursement.valueOf(rs.getString("canal")), rs.getString("reference"),
                rs.getString("encaisse_par"), instant(rs, "date"));
    }
}
