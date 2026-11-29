package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeur;
import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.IdentiteChiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.TypeDocument;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class InscriptionRepositoryAdapter implements InscriptionRepository {

    private static final Set<String> COLONNES_MODIFIABLES = Set.of("statut", "traitee_par", "traitee_le", "motif",
            "operation_yango_id", "erreur_yango", "chauffeur_id", "profil_cree_le", "vehicule_operation_id",
            "vehicule_yango_car_id", "vehicule_erreur", "saisi_par");
    private static final String VIVANT = "statut NOT IN ('REJETEE', 'REJETEE_DOUBLON')";

    private final JdbcClient jdbc;
    private final ObjectMapper objectMapper;

    InscriptionRepositoryAdapter(JdbcClient jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void inserer(UUID prospecteurId, String saisiPar, NouvelleInscription d, IdentiteChiffree identite,
                        List<String> signaux) {
        VehiculeACreer v = d.vehicule();
        jdbc.sql("""
                        INSERT INTO inscription_prospect (id, prospecteur_id, statut, prenom, nom, telephone_chiffre,
                            permis_chiffre, piece_chiffree, empreinte_telephone, empreinte_permis, empreinte_piece,
                            telephone_masque, permis_pays, permis_delivre_le, permis_expire_le, date_naissance,
                            conduit_depuis, latitude, longitude, appareil_id, saisie_le, signaux_fraude,
                            vehicule_marque, vehicule_modele, vehicule_annee, vehicule_couleur,
                            vehicule_immatriculation, vehicule_boite, saisi_par)
                        VALUES (:id, :prospecteur, 'SOUMISE', :prenom, :nom, :tel, :permis, CAST(:piece AS TEXT), :eTel,
                            :ePermis, CAST(:ePiece AS VARCHAR), :masque, :pays, :delivre, :expire, :naissance,
                            :conduit, :lat, :lon, :appareil, :saisie, CAST(:signaux AS jsonb), CAST(:vMarque AS VARCHAR),
                            CAST(:vModele AS VARCHAR), CAST(:vAnnee AS INTEGER), CAST(:vCouleur AS VARCHAR),
                            CAST(:vPlaque AS VARCHAR), CAST(:vBoite AS VARCHAR), CAST(:saisiPar AS VARCHAR))
                        """)
                .param("id", d.id()).param("prospecteur", prospecteurId).param("prenom", d.prenom().trim())
                .param("nom", d.nom().trim()).param("tel", identite.telephoneChiffre())
                .param("permis", identite.permisChiffre()).param("piece", identite.pieceChiffree())
                .param("eTel", identite.empreinteTelephone()).param("ePermis", identite.empreintePermis())
                .param("ePiece", identite.empreintePiece()).param("masque", identite.telephoneMasque())
                .param("pays", d.permisPays() == null || d.permisPays().isBlank() ? "civ" : d.permisPays())
                .param("delivre", Date.valueOf(d.permisDelivreLe())).param("expire", Date.valueOf(d.permisExpireLe()))
                .param("naissance", date(d.dateNaissance())).param("conduit", date(d.conduitDepuis()))
                .param("lat", d.latitude()).param("lon", d.longitude()).param("appareil", d.appareilId())
                .param("saisie", Timestamp.from(d.saisieLe())).param("signaux", json(signaux))
                .param("vMarque", v == null ? null : v.marque()).param("vModele", v == null ? null : v.modele())
                .param("vAnnee", v == null ? null : v.annee())
                .param("vCouleur", v == null ? null : v.couleur().name())
                .param("vPlaque", v == null ? null : v.immatriculation())
                .param("vBoite", v == null ? null : v.boite().name())
                .param("saisiPar", saisiPar)
                .update();
    }

    @Override
    public Optional<InscriptionProspect> findById(UUID id) {
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE id = :id").param("id", id).query(this::lire).optional();
    }

    @Override
    public Optional<InscriptionProspect> findByIdPourMiseAJour(UUID id) {
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE id = :id FOR UPDATE").param("id", id)
                .query(this::lire).optional();
    }

    @Override
    public Optional<InscriptionProspect> findByOperationYangoPourMiseAJour(UUID operationId) {
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE operation_yango_id = :op FOR UPDATE")
                .param("op", operationId).query(this::lire).optional();
    }

    @Override
    public Optional<IdentiteChiffree> identite(UUID id) {
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE id = :id").param("id", id)
                .query((rs, i) -> new IdentiteChiffree(rs.getString("telephone_chiffre"), rs.getString("permis_chiffre"),
                        rs.getString("piece_chiffree"), rs.getString("empreinte_telephone"),
                        rs.getString("empreinte_permis"), rs.getString("empreinte_piece"),
                        rs.getString("telephone_masque")))
                .optional();
    }

    @Override
    public Optional<InscriptionProspect> findByChauffeur(UUID chauffeurId) {
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE chauffeur_id = :c ORDER BY soumise_le DESC LIMIT 1")
                .param("c", chauffeurId).query(this::lire).optional();
    }

    @Override
    public void modifierIdentite(UUID id, IdentiteChauffeur i, IdentiteChiffree c) {
        jdbc.sql("""
                        UPDATE inscription_prospect SET prenom = :prenom, nom = :nom, telephone_chiffre = :tel,
                            permis_chiffre = :permis, empreinte_telephone = :eTel, empreinte_permis = :ePermis,
                            telephone_masque = :masque, permis_pays = COALESCE(CAST(:pays AS VARCHAR), permis_pays),
                            permis_delivre_le = :delivre, permis_expire_le = :expire, date_naissance = :naissance,
                            conduit_depuis = :conduit
                        WHERE id = :id
                        """)
                .param("prenom", i.prenom()).param("nom", i.nom()).param("tel", c.telephoneChiffre())
                .param("permis", c.permisChiffre()).param("eTel", c.empreinteTelephone())
                .param("ePermis", c.empreintePermis()).param("masque", c.telephoneMasque())
                .param("pays", i.permisPays()).param("delivre", Date.valueOf(i.permisDelivreLe()))
                .param("expire", Date.valueOf(i.permisExpireLe())).param("naissance", date(i.dateNaissance()))
                .param("conduit", date(i.conduitDepuis())).param("id", id)
                .update();
    }

    @Override
    public List<InscriptionProspect> findByProspecteur(UUID prospecteurId, int limite) {
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE prospecteur_id = :p ORDER BY soumise_le DESC LIMIT :l")
                .param("p", prospecteurId).param("l", limite).query(this::lire).list();
    }

    @Override
    public List<InscriptionProspect> rechercher(Set<StatutInscription> statuts, int limite) {
        String ordre = statuts.equals(Set.of(StatutInscription.SOUMISE)) ? "soumise_le" : "soumise_le DESC";
        String[] codes = statuts.stream().map(Enum::name).toArray(String[]::new);
        return jdbc.sql("SELECT * FROM inscription_prospect WHERE (cardinality(CAST(:statuts AS varchar[])) = 0"
                        + " OR statut = ANY(CAST(:statuts AS varchar[]))) ORDER BY " + ordre + " LIMIT :l")
                .param("statuts", codes).param("l", limite).query(this::lire).list();
    }

    @Override
    public void mettreAJour(UUID id, Map<String, Object> colonnes) {
        if (!COLONNES_MODIFIABLES.containsAll(colonnes.keySet())) {
            throw new IllegalArgumentException("Colonne non modifiable : " + colonnes.keySet());
        }
        String assignations = colonnes.keySet().stream().map(c -> c + " = :" + c).collect(Collectors.joining(", "));
        Map<String, Object> params = LectureSql.parametres(colonnes);
        params.put("id", id);
        jdbc.sql("UPDATE inscription_prospect SET " + assignations + " WHERE id = :id").params(params).update();
    }

    @Override
    public Optional<UUID> dossierVivantAvecEmpreinte(String eTel, String ePermis, String ePiece) {
        return jdbc.sql("SELECT id FROM inscription_prospect WHERE " + VIVANT
                        + " AND (empreinte_telephone = :t OR empreinte_permis = :p OR empreinte_piece = CAST(:i AS VARCHAR)) LIMIT 1")
                .param("t", eTel).param("p", ePermis).param("i", ePiece).query(UUID.class).optional();
    }

    @Override
    public Optional<UUID> autreDossierVivant(String eTel, String ePermis, UUID sauf) {
        return jdbc.sql("SELECT id FROM inscription_prospect WHERE " + VIVANT + " AND id <> :sauf"
                        + " AND (empreinte_telephone = CAST(:t AS VARCHAR) OR empreinte_permis = CAST(:p AS VARCHAR)) LIMIT 1")
                .param("t", eTel).param("p", ePermis).param("sauf", sauf == null ? new UUID(0, 0) : sauf)
                .query(UUID.class).optional();
    }

    @Override
    public long compterDepuis(UUID prospecteurId, Instant depuis) {
        return jdbc.sql("SELECT count(*) FROM inscription_prospect WHERE prospecteur_id = :p AND soumise_le >= :d")
                .param("p", prospecteurId).param("d", Timestamp.from(depuis)).query(Long.class).single();
    }

    @Override
    public boolean appareilUtiliseParUnAutre(String appareilId, UUID prospecteurId) {
        return jdbc.sql("SELECT count(*) > 0 FROM inscription_prospect WHERE appareil_id = :a AND prospecteur_id <> :p")
                .param("a", appareilId).param("p", prospecteurId).query(Boolean.class).single();
    }

    @Override
    public long compterProches(BigDecimal latitude, BigDecimal longitude, BigDecimal ecart, Instant depuis) {
        return jdbc.sql("""
                        SELECT count(*) FROM inscription_prospect
                         WHERE soumise_le >= :d AND abs(latitude - :lat) <= :e AND abs(longitude - :lon) <= :e
                        """)
                .param("d", Timestamp.from(depuis)).param("lat", latitude).param("lon", longitude).param("e", ecart)
                .query(Long.class).single();
    }

    @Override
    public void enregistrerDocument(DocumentInscription d) {
        jdbc.sql("""
                        INSERT INTO document_inscription (id, inscription_id, type, cle_stockage, content_type, taille,
                            latitude, longitude, pris_le)
                        VALUES (:id, :inscription, :type, :cle, :ct, :taille, :lat, :lon, :pris)
                        ON CONFLICT (inscription_id, type) DO UPDATE
                           SET cle_stockage = EXCLUDED.cle_stockage, content_type = EXCLUDED.content_type,
                               taille = EXCLUDED.taille, latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude,
                               pris_le = EXCLUDED.pris_le, cree_le = now()
                        """)
                .param("id", d.id()).param("inscription", d.inscriptionId()).param("type", d.type().name())
                .param("cle", d.cleStockage()).param("ct", d.contentType()).param("taille", d.taille())
                .param("lat", d.latitude()).param("lon", d.longitude()).param("pris", Timestamp.from(d.prisLe()))
                .update();
    }

    @Override
    public Optional<DocumentInscription> document(UUID inscriptionId, UUID documentId) {
        return jdbc.sql("SELECT * FROM document_inscription WHERE inscription_id = :i AND id = :d")
                .param("i", inscriptionId).param("d", documentId).query(InscriptionRepositoryAdapter::lireDocument)
                .optional();
    }

    private InscriptionProspect lire(ResultSet rs, int ligne) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        return new InscriptionProspect(id, rs.getObject("prospecteur_id", UUID.class),
                StatutInscription.valueOf(rs.getString("statut")), rs.getString("prenom"), rs.getString("nom"),
                rs.getString("telephone_masque"), rs.getString("permis_pays"), localDate(rs, "permis_delivre_le"),
                localDate(rs, "permis_expire_le"), localDate(rs, "date_naissance"), localDate(rs, "conduit_depuis"),
                rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"), rs.getString("appareil_id"),
                LectureSql.instant(rs, "saisie_le"), LectureSql.instant(rs, "soumise_le"),
                signaux(rs.getString("signaux_fraude")), rs.getString("traitee_par"), LectureSql.instant(rs, "traitee_le"),
                rs.getString("motif"), rs.getObject("operation_yango_id", UUID.class), rs.getString("erreur_yango"),
                rs.getObject("chauffeur_id", UUID.class), LectureSql.instant(rs, "profil_cree_le"), vehicule(rs),
                rs.getString("vehicule_yango_car_id"), rs.getString("vehicule_erreur"),
                jdbc.sql("SELECT * FROM document_inscription WHERE inscription_id = :i ORDER BY type")
                        .param("i", id).query(InscriptionRepositoryAdapter::lireDocument).list());
    }

    private static VehiculeACreer vehicule(ResultSet rs) throws SQLException {
        String plaque = rs.getString("vehicule_immatriculation");
        return plaque == null ? null : new VehiculeACreer(rs.getString("vehicule_marque"),
                rs.getString("vehicule_modele"), rs.getInt("vehicule_annee"),
                CouleurVehicule.valueOf(rs.getString("vehicule_couleur")), plaque,
                BoiteVitesses.valueOf(rs.getString("vehicule_boite")));
    }

    private static DocumentInscription lireDocument(ResultSet rs, int ligne) throws SQLException {
        return new DocumentInscription(rs.getObject("id", UUID.class), rs.getObject("inscription_id", UUID.class),
                TypeDocument.valueOf(rs.getString("type")), rs.getString("cle_stockage"), rs.getString("content_type"),
                rs.getInt("taille"), rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"),
                rs.getTimestamp("pris_le").toInstant());
    }

    private static LocalDate localDate(ResultSet rs, String colonne) throws SQLException {
        Date date = rs.getDate(colonne);
        return date == null ? null : date.toLocalDate();
    }

    private static Date date(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }

    private String json(List<String> valeurs) {
        try {
            return objectMapper.writeValueAsString(valeurs);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<String> signaux(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
