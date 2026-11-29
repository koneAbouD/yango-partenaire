package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.yango.Immatriculations;
import ci.tmk.partenaire.application.domain.yango.VehiculeDuParc;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class VehiculeParcRepositoryAdapter implements VehiculeParcRepository {

    /** Chauffeurs liés au véhicule {@code p}, « Prénom Nom » séparés par des virgules. */
    private static final String CONDUCTEURS = "(SELECT string_agg(trim(coalesce(c.prenom, '') || ' ' || "
            + "coalesce(c.nom, '')), ', ' ORDER BY c.prenom) FROM vehicule v JOIN chauffeur c ON c.id = v.chauffeur_id"
            + " WHERE v.yango_car_id = p.yango_car_id)";

    private final JdbcClient jdbc;

    VehiculeParcRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrer(List<VehiculeParcYango> vehicules, Instant vuLe) {
        for (VehiculeParcYango v : vehicules) {
            if (v.yangoCarId() == null) {
                continue;
            }
            jdbc.sql("""
                            INSERT INTO vehicule_parc (yango_car_id, immatriculation, immatriculation_normalisee, marque,
                                modele, annee, couleur, statut, vu_le, maj_le)
                            VALUES (:id, :plaque, :normalisee, :marque, :modele, :annee, :couleur, :statut, :vu, now())
                            ON CONFLICT (yango_car_id) DO UPDATE SET immatriculation = EXCLUDED.immatriculation,
                                immatriculation_normalisee = EXCLUDED.immatriculation_normalisee,
                                marque = EXCLUDED.marque, modele = EXCLUDED.modele, annee = EXCLUDED.annee,
                                couleur = EXCLUDED.couleur, statut = EXCLUDED.statut, vu_le = EXCLUDED.vu_le,
                                maj_le = now()
                            """)
                    .param("id", v.yangoCarId()).param("plaque", v.immatriculation())
                    .param("normalisee", Immatriculations.normaliser(v.immatriculation()))
                    .param("marque", v.marque()).param("modele", v.modele()).param("annee", v.annee())
                    .param("couleur", v.couleur()).param("statut", v.statut()).param("vu", Timestamp.from(vuLe))
                    .update();
        }
    }

    @Override
    public int retirerNonVusDepuis(Instant debut) {
        return jdbc.sql("DELETE FROM vehicule_parc WHERE vu_le < :debut").param("debut", Timestamp.from(debut)).update();
    }

    @Override
    public Optional<VehiculeParcYango> parImmatriculation(String immatriculationNormalisee) {
        return jdbc.sql("""
                        SELECT * FROM vehicule_parc WHERE immatriculation_normalisee = :plaque
                         ORDER BY maj_le DESC LIMIT 1
                        """)
                .param("plaque", immatriculationNormalisee)
                .query((rs, i) -> new VehiculeParcYango(rs.getString("yango_car_id"), rs.getString("immatriculation"),
                        rs.getString("marque"), rs.getString("modele"), (Integer) rs.getObject("annee"),
                        rs.getString("couleur"), rs.getString("statut")))
                .optional();
    }

    @Override
    public List<VehiculeDuParc> rechercher(String texte, int limite) {
        String plaque = Immatriculations.normaliser(texte);
        String motif = texte == null || texte.isBlank() ? null : "%" + texte.trim().toLowerCase() + "%";
        return jdbc.sql("""
                        SELECT p.*, {conducteurs} AS conducteurs
                          FROM vehicule_parc p
                         WHERE CAST(:motif AS VARCHAR) IS NULL
                            OR p.immatriculation_normalisee LIKE '%' || CAST(:plaque AS VARCHAR) || '%'
                            OR lower(coalesce(p.marque, '') || ' ' || coalesce(p.modele, '')) LIKE CAST(:motif AS VARCHAR)
                         ORDER BY p.immatriculation_normalisee
                         LIMIT :limite
                        """.replace("{conducteurs}", CONDUCTEURS))
                .param("motif", motif).param("plaque", plaque == null ? "" : plaque).param("limite", limite)
                .query(VehiculeParcRepositoryAdapter::versVehiculeDuParc)
                .list();
    }

    @Override
    public Optional<VehiculeDuParc> parId(String yangoCarId) {
        return jdbc.sql("SELECT p.*, " + CONDUCTEURS + " AS conducteurs FROM vehicule_parc p WHERE p.yango_car_id = :id")
                .param("id", yangoCarId)
                .query(VehiculeParcRepositoryAdapter::versVehiculeDuParc)
                .optional();
    }

    private static VehiculeDuParc versVehiculeDuParc(ResultSet rs, int ligne) throws SQLException {
        String conducteurs = rs.getString("conducteurs");
        return new VehiculeDuParc(
                new VehiculeParcYango(rs.getString("yango_car_id"), rs.getString("immatriculation"),
                        rs.getString("marque"), rs.getString("modele"), (Integer) rs.getObject("annee"),
                        rs.getString("couleur"), rs.getString("statut")),
                conducteurs == null || conducteurs.isBlank() ? List.of() : List.of(conducteurs.split(", ")),
                rs.getTimestamp("maj_le").toInstant());
    }

    @Override
    public long compter() {
        return jdbc.sql("SELECT count(*) FROM vehicule_parc").query(Long.class).single();
    }
}
