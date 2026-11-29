package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import ci.tmk.partenaire.application.domain.prospection.DemandeVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.ports.persistence.DemandeVehiculeRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DemandeVehiculeRepositoryAdapter implements DemandeVehiculeRepository {

    private static final String AVEC_NOMS = """
            SELECT d.*, trim(coalesce(c.prenom, '') || ' ' || coalesce(c.nom, '')) AS chauffeur_nom,
                   p.nom AS prospecteur_nom
              FROM demande_vehicule d
              JOIN chauffeur c ON c.id = d.chauffeur_id
              JOIN prospecteur p ON p.id = d.prospecteur_id
            """;

    private final JdbcClient jdbc;

    DemandeVehiculeRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void inserer(DemandeVehicule d) {
        VehiculeACreer v = d.vehicule();
        jdbc.sql("""
                        INSERT INTO demande_vehicule (id, prospecteur_id, inscription_id, chauffeur_id, marque, modele,
                            annee, couleur, immatriculation, boite, statut, cree_le)
                        VALUES (:id, :prospecteur, :inscription, :chauffeur, :marque, :modele, :annee, :couleur,
                            :plaque, :boite, :statut, :creeLe)
                        """)
                .param("id", d.id()).param("prospecteur", d.prospecteurId()).param("inscription", d.inscriptionId())
                .param("chauffeur", d.chauffeurId()).param("marque", v.marque()).param("modele", v.modele())
                .param("annee", v.annee()).param("couleur", v.couleur().name()).param("plaque", v.immatriculation())
                .param("boite", v.boite().name()).param("statut", d.statut().name())
                .param("creeLe", Timestamp.from(d.creeLe()))
                .update();
    }

    @Override
    public List<DemandeVehicule> enAttente() {
        return jdbc.sql(AVEC_NOMS + " WHERE d.statut = 'EN_ATTENTE' ORDER BY d.cree_le").query(this::lire).list();
    }

    @Override
    public List<DemandeVehicule> rechercher(Set<DemandeVehicule.Statut> statuts, int limite) {
        String[] codes = statuts.stream().map(Enum::name).toArray(String[]::new);
        return jdbc.sql(AVEC_NOMS + " WHERE (cardinality(CAST(:statuts AS varchar[])) = 0"
                        + " OR d.statut = ANY(CAST(:statuts AS varchar[]))) ORDER BY d.cree_le DESC LIMIT :l")
                .param("statuts", codes).param("l", limite).query(this::lire).list();
    }

    @Override
    public Optional<DemandeVehicule> parIdVerrouille(UUID id) {
        return jdbc.sql(AVEC_NOMS + " WHERE d.id = :id FOR UPDATE OF d").param("id", id).query(this::lire).optional();
    }

    @Override
    public Optional<DemandeVehicule> derniere(UUID inscriptionId) {
        return jdbc.sql(AVEC_NOMS + " WHERE d.inscription_id = :i ORDER BY d.cree_le DESC LIMIT 1")
                .param("i", inscriptionId).query(this::lire).optional();
    }

    @Override
    public boolean enAttentePourPlaque(String immatriculation) {
        return jdbc.sql("SELECT count(*) FROM demande_vehicule WHERE statut = 'EN_ATTENTE' AND immatriculation = :p")
                .param("p", immatriculation).query(Long.class).single() > 0;
    }

    @Override
    public void decider(UUID id, DemandeVehicule.Statut statut, String par, Instant le, String motif, String yangoCarId) {
        jdbc.sql("""
                        UPDATE demande_vehicule SET statut = :statut, decide_par = :par, decide_le = :le,
                            motif = CAST(:motif AS TEXT), yango_car_id = CAST(:car AS VARCHAR)
                         WHERE id = :id
                        """)
                .param("statut", statut.name()).param("par", par).param("le", Timestamp.from(le))
                .param("motif", motif).param("car", yangoCarId).param("id", id).update();
    }

    private DemandeVehicule lire(ResultSet rs, int ligne) throws SQLException {
        Timestamp decide = rs.getTimestamp("decide_le");
        return new DemandeVehicule(rs.getObject("id", UUID.class), rs.getObject("prospecteur_id", UUID.class),
                rs.getObject("inscription_id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                new VehiculeACreer(rs.getString("marque"), rs.getString("modele"), rs.getInt("annee"),
                        CouleurVehicule.valueOf(rs.getString("couleur")), rs.getString("immatriculation"),
                        BoiteVitesses.valueOf(rs.getString("boite"))),
                DemandeVehicule.Statut.valueOf(rs.getString("statut")), rs.getTimestamp("cree_le").toInstant(),
                rs.getString("decide_par"), decide == null ? null : decide.toInstant(), rs.getString("motif"),
                rs.getString("yango_car_id"), rs.getString("chauffeur_nom"), rs.getString("prospecteur_nom"));
    }
}
