package ci.tmk.partenaire.activite.internal;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.activite.ActiviteJour;
import ci.tmk.partenaire.activite.ActiviteService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ActiviteServiceImpl implements ActiviteService {

    private final JdbcClient jdbc;

    ActiviteServiceImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActiviteJour> activite(UUID chauffeurId, LocalDate du, LocalDate au) {
        return jdbc.sql("""
                        SELECT * FROM activite_journaliere
                         WHERE chauffeur_id = :c AND date BETWEEN :du AND :au ORDER BY date
                        """)
                .param("c", chauffeurId).param("du", Date.valueOf(du)).param("au", Date.valueOf(au))
                .query((rs, i) -> new ActiviteJour(chauffeurId, rs.getDate("date").toLocalDate(),
                        rs.getInt("nb_courses_terminees"), rs.getInt("nb_annulees"), rs.getBigDecimal("heures_connexion"),
                        rs.getLong("revenu_brut"), rs.getLong("marge_partenaire")))
                .list();
    }

    @Override
    @Transactional(readOnly = true)
    public ActiviteJour cumul(UUID chauffeurId, LocalDate du, LocalDate au) {
        return jdbc.sql("""
                        SELECT COALESCE(SUM(nb_courses_terminees), 0) AS courses, COALESCE(SUM(nb_annulees), 0) AS annulees,
                               COALESCE(SUM(heures_connexion), 0) AS heures, COALESCE(SUM(revenu_brut), 0) AS revenu,
                               COALESCE(SUM(marge_partenaire), 0) AS marge
                          FROM activite_journaliere WHERE chauffeur_id = :c AND date BETWEEN :du AND :au
                        """)
                .param("c", chauffeurId).param("du", Date.valueOf(du)).param("au", Date.valueOf(au))
                .query((rs, i) -> new ActiviteJour(chauffeurId, du, rs.getInt("courses"), rs.getInt("annulees"),
                        rs.getBigDecimal("heures") == null ? BigDecimal.ZERO : rs.getBigDecimal("heures"),
                        rs.getLong("revenu"), rs.getLong("marge")))
                .single();
    }
}
