package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.AffectationVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.ChangementVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurExistant;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.FiltreChauffeurs;
import ci.tmk.partenaire.application.domain.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ChauffeurRepositoryAdapter implements ChauffeurRepository {

    private static final String COLONNES = """
            id, yango_driver_id, prenom, nom, telephone, statut, work_status_yango, work_status_depuis,
            current_status_yango, work_rule_id, solde_yango, limite_solde_yango, niveau, plafond_personnalise,
            retenue_autorisee, prospecteur_id, parrain_id, maj_yango_le
            """;

    private final JdbcClient jdbc;

    ChauffeurRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<FicheChauffeur> findById(UUID id) {
        return jdbc.sql("SELECT " + COLONNES + " FROM chauffeur WHERE id = :id").param("id", id)
                .query(ChauffeurRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<FicheChauffeur> findByTelephone(String telephone) {
        return jdbc.sql("SELECT " + COLONNES + " FROM chauffeur WHERE telephone = :tel ORDER BY cree_le LIMIT 1")
                .param("tel", telephone).query(ChauffeurRepositoryAdapter::lire).optional();
    }

    @Override
    public List<FicheChauffeur> rechercher(FiltreChauffeurs filtre) {
        StringBuilder sql = new StringBuilder("SELECT " + COLONNES + " FROM chauffeur WHERE true");
        Map<String, Object> params = new HashMap<>();
        if (filtre.statut() != null) {
            sql.append(" AND statut = :statut");
            params.put("statut", filtre.statut().name());
        }
        if (filtre.niveau() != null) {
            sql.append(" AND niveau = :niveau");
            params.put("niveau", filtre.niveau());
        }
        if (filtre.workStatus() != null) {
            sql.append(" AND work_status_yango = :workStatus");
            params.put("workStatus", filtre.workStatus());
        }
        if (filtre.texte() != null && !filtre.texte().isBlank()) {
            sql.append(" AND (nom ILIKE :texte OR prenom ILIKE :texte OR telephone LIKE :texte)");
            params.put("texte", "%" + filtre.texte().trim() + "%");
        }
        sql.append(" ORDER BY nom, prenom, id LIMIT :limite OFFSET :offset");
        params.put("limite", Math.min(Math.max(filtre.limite(), 1), 500));
        params.put("offset", Math.max(filtre.offset(), 0));
        return jdbc.sql(sql.toString()).params(params).query(ChauffeurRepositoryAdapter::lire).list();
    }

    @Override
    public Map<String, UUID> idsParYangoDriverId(Collection<String> yangoDriverIds) {
        if (yangoDriverIds.isEmpty()) {
            return Map.of();
        }
        Map<String, UUID> resultat = new HashMap<>();
        jdbc.sql("SELECT yango_driver_id, id FROM chauffeur WHERE yango_driver_id IN (:ids)")
                .param("ids", new ArrayList<>(yangoDriverIds))
                .query(rs -> {
                    resultat.put(rs.getString("yango_driver_id"), rs.getObject("id", UUID.class));
                });
        return resultat;
    }

    @Override
    public void modifierCredit(UUID id, Long plafondPersonnalise, boolean retenueAutorisee) {
        jdbc.sql("UPDATE chauffeur SET plafond_personnalise = :plafond, retenue_autorisee = :retenue WHERE id = :id")
                .param("plafond", plafondPersonnalise).param("retenue", retenueAutorisee).param("id", id)
                .update();
    }

    @Override
    public void modifierIdentite(UUID id, String prenom, String nom, String telephone, String permisNormalise) {
        jdbc.sql("""
                        UPDATE chauffeur SET prenom = :prenom, nom = :nom, telephone = :tel,
                            permis_normalise = COALESCE(CAST(:permis AS VARCHAR), permis_normalise)
                        WHERE id = :id
                        """)
                .param("prenom", prenom).param("nom", nom).param("tel", telephone).param("permis", permisNormalise)
                .param("id", id).update();
    }

    @Override
    public Optional<String> permisDe(UUID id) {
        return jdbc.sql("SELECT permis_normalise FROM chauffeur WHERE id = :id AND permis_normalise IS NOT NULL")
                .param("id", id).query(String.class).optional();
    }

    @Override
    public Optional<FicheChauffeur> autreChauffeurAvec(String telephone, String permisNormalise, UUID sauf) {
        return jdbc.sql("SELECT " + COLONNES + " FROM chauffeur WHERE id <> :sauf AND (telephone = CAST(:tel AS VARCHAR)"
                        + " OR regexp_replace(upper(permis_normalise), '[^A-Z0-9]', '', 'g') = CAST(:permis AS VARCHAR))"
                        + " ORDER BY cree_le LIMIT 1")
                .param("tel", telephone).param("permis", permisNormalise)
                .param("sauf", sauf == null ? new UUID(0, 0) : sauf)
                .query(ChauffeurRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<ChauffeurExistant> verrouillerParYangoDriverId(String yangoDriverId) {
        return jdbc.sql("SELECT id, work_status_yango, telephone FROM chauffeur WHERE yango_driver_id = :yangoId FOR UPDATE")
                .param("yangoId", yangoDriverId)
                .query((rs, i) -> new ChauffeurExistant(rs.getObject("id", UUID.class),
                        rs.getString("work_status_yango"), rs.getString("telephone")))
                .optional();
    }

    @Override
    public UUID creerDepuisYango(ProfilChauffeurYango profil, String telephone, Instant maintenant) {
        return jdbc.sql("""
                        INSERT INTO chauffeur (yango_driver_id, nom, prenom, telephone, permis_normalise,
                            work_status_yango, work_status_depuis, current_status_yango, work_rule_id,
                            solde_yango, limite_solde_yango, date_inscription, cree_yango_le, maj_yango_le)
                        VALUES (:yangoId, :nom, :prenom, :telephone, :permis, :workStatus, :maintenant,
                            :currentStatus, :workRuleId, :solde, :limite, :creeYango, :creeYango, :majYango)
                        RETURNING id
                        """)
                .params(parametres(profil, telephone, maintenant))
                .query(UUID.class).single();
    }

    @Override
    public void mettreAJourDepuisYango(UUID id, ProfilChauffeurYango profil, String telephone, Instant maintenant) {
        jdbc.sql("""
                        UPDATE chauffeur
                           SET nom = :nom, prenom = :prenom, telephone = :telephone, permis_normalise = :permis,
                               work_status_depuis = CASE WHEN work_status_yango IS DISTINCT FROM :workStatus
                                                         THEN :maintenant ELSE work_status_depuis END,
                               work_status_yango = :workStatus, current_status_yango = :currentStatus,
                               work_rule_id = :workRuleId, solde_yango = :solde, limite_solde_yango = :limite,
                               cree_yango_le = COALESCE(cree_yango_le, :creeYango), maj_yango_le = :majYango
                         WHERE id = :id
                        """)
                .params(parametres(profil, telephone, maintenant))
                .param("id", id)
                .update();
    }

    @Override
    public void enregistrerVehicule(UUID chauffeurId, ProfilChauffeurYango.VehiculeYango vehicule) {
        // Un seul véhicule courant : celui que Yango lie au chauffeur. Les autres lignes (ancien véhicule) partent.
        jdbc.sql("DELETE FROM vehicule WHERE chauffeur_id = :chauffeurId AND yango_car_id <> :carId")
                .param("chauffeurId", chauffeurId).param("carId", vehicule == null ? "" : vehicule.yangoCarId())
                .update();
        if (vehicule == null) {
            return;
        }
        jdbc.sql("""
                        INSERT INTO vehicule (chauffeur_id, yango_car_id, immatriculation, marque, modele)
                        VALUES (:chauffeurId, :carId, :immatriculation, :marque, :modele)
                        ON CONFLICT (chauffeur_id, yango_car_id) DO UPDATE
                           SET immatriculation = EXCLUDED.immatriculation, marque = EXCLUDED.marque,
                               modele = EXCLUDED.modele
                        """)
                .param("chauffeurId", chauffeurId).param("carId", vehicule.yangoCarId())
                .param("immatriculation", vehicule.immatriculation()).param("marque", vehicule.marque())
                .param("modele", vehicule.modele())
                .update();
    }

    @Override
    public void actualiserVehicule(Vehicule v) {
        jdbc.sql("""
                        UPDATE vehicule SET immatriculation = :immatriculation, marque = :marque, modele = :modele
                         WHERE yango_car_id = :carId
                        """)
                .param("carId", v.yangoCarId()).param("immatriculation", v.immatriculation())
                .param("marque", v.marque()).param("modele", v.modele())
                .update();
    }

    @Override
    public Optional<Vehicule> vehiculeDe(UUID chauffeurId) {
        return jdbc.sql("SELECT yango_car_id, immatriculation, marque, modele FROM vehicule WHERE chauffeur_id = :id"
                        + " ORDER BY yango_car_id LIMIT 1")
                .param("id", chauffeurId)
                .query((rs, i) -> new Vehicule(rs.getString("yango_car_id"), rs.getString("immatriculation"),
                        rs.getString("marque"), rs.getString("modele")))
                .optional();
    }

    @Override
    public List<FicheChauffeur> autresConducteurs(String yangoCarId, UUID sauf) {
        return jdbc.sql("SELECT " + COLONNES + """
                         FROM chauffeur
                        WHERE statut = 'ACTIF' AND id <> :sauf
                          AND id IN (SELECT chauffeur_id FROM vehicule WHERE yango_car_id = :carId)
                        ORDER BY prenom, nom
                        """)
                .param("sauf", sauf).param("carId", yangoCarId).query(ChauffeurRepositoryAdapter::lire).list();
    }

    @Override
    public void enregistrerChangementVehicule(UUID chauffeurId, ChangementVehicule c) {
        Vehicule a = c.ancien();
        Vehicule n = c.nouveau();
        jdbc.sql("""
                        INSERT INTO changement_vehicule (chauffeur_id, ancien_yango_car_id, ancienne_immatriculation,
                            ancienne_marque, ancien_modele, nouveau_yango_car_id, nouvelle_immatriculation, nouvelle_marque,
                            nouveau_modele, origine, date)
                        VALUES (:chauffeur, :aCar, :aImmat, :aMarque, :aModele, :nCar, :nImmat, :nMarque, :nModele,
                            :origine, :date)
                        """)
                .param("chauffeur", chauffeurId)
                .param("aCar", a == null ? null : a.yangoCarId()).param("aImmat", a == null ? null : a.immatriculation())
                .param("aMarque", a == null ? null : a.marque()).param("aModele", a == null ? null : a.modele())
                .param("nCar", n == null ? null : n.yangoCarId()).param("nImmat", n == null ? null : n.immatriculation())
                .param("nMarque", n == null ? null : n.marque()).param("nModele", n == null ? null : n.modele())
                .param("origine", c.origine().name())
                .param("date", Timestamp.from(c.date()))
                .update();
    }

    @Override
    public List<ChangementVehicule> changementsVehicule(UUID chauffeurId, int limite) {
        return jdbc.sql("""
                        SELECT * FROM changement_vehicule WHERE chauffeur_id = :chauffeur
                        ORDER BY date DESC LIMIT :limite
                        """)
                .param("chauffeur", chauffeurId).param("limite", limite)
                .query((rs, i) -> new ChangementVehicule(
                        rs.getTimestamp("date").toInstant(),
                        vehiculeOuNull(rs.getString("ancien_yango_car_id"), rs.getString("ancienne_immatriculation"),
                                rs.getString("ancienne_marque"), rs.getString("ancien_modele")),
                        vehiculeOuNull(rs.getString("nouveau_yango_car_id"), rs.getString("nouvelle_immatriculation"),
                                rs.getString("nouvelle_marque"), rs.getString("nouveau_modele")),
                        ChangementVehicule.Origine.valueOf(rs.getString("origine"))))
                .list();
    }

    @Override
    public int compterChangementsVehicule(UUID chauffeurId, Instant depuis) {
        return jdbc.sql("""
                        SELECT count(*) FROM changement_vehicule
                         WHERE chauffeur_id = :c AND origine = 'APPLICATION' AND date > :depuis
                        """)
                .param("c", chauffeurId).param("depuis", LectureSql.horodatage(depuis)).query(Integer.class).single();
    }

    @Override
    public List<FicheChauffeur> chauffeursDuVehicule(String yangoCarId) {
        return jdbc.sql("SELECT " + COLONNES + """
                         FROM chauffeur
                        WHERE id IN (SELECT chauffeur_id FROM vehicule WHERE yango_car_id = :carId)
                        ORDER BY prenom, nom
                        """)
                .param("carId", yangoCarId).query(ChauffeurRepositoryAdapter::lire).list();
    }

    @Override
    public List<AffectationVehicule> affectationsDuVehicule(String yangoCarId, int limite) {
        // Un changement d'un véhicule à lui-même n'existe pas : chaque ligne est une prise ou un départ.
        return jdbc.sql("""
                        SELECT cv.date, cv.chauffeur_id, cv.origine,
                               CASE WHEN cv.nouveau_yango_car_id = :carId THEN 'PRIS' ELSE 'QUITTE' END AS evenement,
                               trim(coalesce(c.prenom, '') || ' ' || coalesce(c.nom, '')) AS nom
                          FROM changement_vehicule cv JOIN chauffeur c ON c.id = cv.chauffeur_id
                         WHERE cv.nouveau_yango_car_id = :carId OR cv.ancien_yango_car_id = :carId
                         ORDER BY cv.date DESC LIMIT :limite
                        """)
                .param("carId", yangoCarId).param("limite", limite)
                .query((rs, i) -> new AffectationVehicule(rs.getTimestamp("date").toInstant(),
                        rs.getObject("chauffeur_id", UUID.class), rs.getString("nom"),
                        AffectationVehicule.Evenement.valueOf(rs.getString("evenement")),
                        ChangementVehicule.Origine.valueOf(rs.getString("origine"))))
                .list();
    }

    private static Vehicule vehiculeOuNull(String carId, String immatriculation, String marque, String modele) {
        return carId == null ? null : new Vehicule(carId, immatriculation, marque, modele);
    }

    @Override
    public Optional<FicheChauffeur> findByTelephoneOuPermis(String telephone, String permisNormalise) {
        return jdbc.sql("SELECT " + COLONNES + " FROM chauffeur WHERE telephone = :tel"
                        + " OR (CAST(:permis AS varchar) <> '' AND regexp_replace(upper(permis_normalise), '[^A-Z0-9]', '', 'g') = :permis)"
                        + " ORDER BY cree_le LIMIT 1")
                .param("tel", telephone).param("permis", permisNormalise == null ? "" : permisNormalise)
                .query(ChauffeurRepositoryAdapter::lire).optional();
    }

    @Override
    public UUID enregistrerDepuisInscription(String yangoDriverId, String prenom, String nom, String telephone,
                                             String permisNormalise, UUID prospecteurId, Instant maintenant) {
        return jdbc.sql("""
                        INSERT INTO chauffeur (yango_driver_id, prenom, nom, telephone, permis_normalise, prospecteur_id,
                            date_inscription, work_status_yango, work_status_depuis)
                        VALUES (:yango, :prenom, :nom, :tel, :permis, :prospecteur, :le, 'working', :le)
                        ON CONFLICT (yango_driver_id) DO UPDATE
                           SET prospecteur_id = EXCLUDED.prospecteur_id, date_inscription = EXCLUDED.date_inscription
                        RETURNING id
                        """)
                .param("yango", yangoDriverId).param("prenom", prenom).param("nom", nom).param("tel", telephone)
                .param("permis", permisNormalise).param("prospecteur", prospecteurId)
                .param("le", Timestamp.from(maintenant))
                .query(UUID.class).single();
    }

    private static Map<String, Object> parametres(ProfilChauffeurYango profil, String telephone, Instant maintenant) {
        Map<String, Object> p = new HashMap<>();
        p.put("yangoId", profil.yangoDriverId());
        p.put("nom", profil.nom());
        p.put("prenom", profil.prenom());
        p.put("telephone", telephone);
        p.put("permis", profil.permisNormalise());
        p.put("workStatus", profil.workStatus());
        p.put("maintenant", Timestamp.from(maintenant));
        p.put("currentStatus", profil.currentStatus());
        p.put("workRuleId", profil.workRuleId());
        p.put("solde", profil.solde());
        p.put("limite", profil.limiteSolde());
        p.put("creeYango", profil.creeLe() == null ? null : Timestamp.from(profil.creeLe().toInstant()));
        p.put("majYango", profil.majLe() == null ? null : Timestamp.from(profil.majLe().toInstant()));
        return p;
    }

    private static FicheChauffeur lire(ResultSet rs, int ligne) throws SQLException {
        return new FicheChauffeur(
                rs.getObject("id", UUID.class),
                rs.getString("yango_driver_id"),
                rs.getString("prenom"),
                rs.getString("nom"),
                rs.getString("telephone"),
                StatutChauffeur.valueOf(rs.getString("statut")),
                rs.getString("work_status_yango"),
                LectureSql.instant(rs, "work_status_depuis"),
                rs.getString("current_status_yango"),
                rs.getString("work_rule_id"),
                rs.getObject("solde_yango", Long.class),
                rs.getObject("limite_solde_yango", Long.class),
                rs.getString("niveau"),
                rs.getObject("plafond_personnalise", Long.class),
                rs.getBoolean("retenue_autorisee"),
                rs.getObject("prospecteur_id", UUID.class),
                rs.getObject("parrain_id", UUID.class),
                LectureSql.instant(rs, "maj_yango_le"));
    }
}
