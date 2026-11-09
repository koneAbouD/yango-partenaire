package ci.tmk.partenaire.yango.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ci.tmk.partenaire.yango.FluxSync;
import ci.tmk.partenaire.yango.SyncEtat;
import ci.tmk.partenaire.yango.SyncEtatService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class SyncEtatServiceImpl implements SyncEtatService {

    private final JdbcClient jdbc;
    private final Clock horloge;

    SyncEtatServiceImpl(JdbcClient jdbc, Clock horloge) {
        this.jdbc = jdbc;
        this.horloge = horloge;
    }

    @Override
    @Transactional(readOnly = true)
    public SyncEtat lire(FluxSync flux) {
        return jdbc.sql("SELECT * FROM sync_etat WHERE flux = :flux")
                .param("flux", flux.name())
                .query(SyncEtatServiceImpl::lireLigne)
                .optional()
                .orElseGet(() -> SyncEtat.vierge(flux));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SyncEtat> tous() {
        Map<FluxSync, SyncEtat> existants = jdbc.sql("SELECT * FROM sync_etat")
                .query(SyncEtatServiceImpl::lireLigne).list().stream()
                .collect(Collectors.toMap(SyncEtat::flux, Function.identity()));
        return Arrays.stream(FluxSync.values())
                .map(f -> existants.getOrDefault(f, SyncEtat.vierge(f)))
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrerSucces(FluxSync flux, Instant fenetreDebut, Instant fenetreFin, String curseur) {
        jdbc.sql("""
                        INSERT INTO sync_etat (flux, curseur, fenetre_debut, fenetre_fin, dernier_succes)
                        VALUES (:flux, :curseur, :debut, :fin, :maintenant)
                        ON CONFLICT (flux) DO UPDATE
                           SET curseur = EXCLUDED.curseur, fenetre_debut = EXCLUDED.fenetre_debut,
                               fenetre_fin = EXCLUDED.fenetre_fin, dernier_succes = EXCLUDED.dernier_succes
                        """)
                .param("flux", flux.name())
                .param("curseur", curseur)
                .param("debut", horodatage(fenetreDebut))
                .param("fin", horodatage(fenetreFin))
                .param("maintenant", Timestamp.from(horloge.instant()))
                .update();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrerErreur(FluxSync flux, String erreur) {
        jdbc.sql("""
                        INSERT INTO sync_etat (flux, derniere_erreur, derniere_erreur_le)
                        VALUES (:flux, :erreur, :maintenant)
                        ON CONFLICT (flux) DO UPDATE
                           SET derniere_erreur = EXCLUDED.derniere_erreur,
                               derniere_erreur_le = EXCLUDED.derniere_erreur_le
                        """)
                .param("flux", flux.name())
                .param("erreur", erreur)
                .param("maintenant", Timestamp.from(horloge.instant()))
                .update();
    }

    private static Timestamp horodatage(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(ResultSet rs, String colonne) throws SQLException {
        Timestamp ts = rs.getTimestamp(colonne);
        return ts == null ? null : ts.toInstant();
    }

    private static SyncEtat lireLigne(ResultSet rs, int ligne) throws SQLException {
        return new SyncEtat(FluxSync.valueOf(rs.getString("flux")), rs.getString("curseur"),
                instant(rs, "fenetre_debut"), instant(rs, "fenetre_fin"), instant(rs, "dernier_succes"),
                rs.getString("derniere_erreur"), instant(rs, "derniere_erreur_le"));
    }
}
