package ci.tmk.partenaire.chauffeur.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.yango.FluxSync;
import ci.tmk.partenaire.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.yango.SyncEtat;
import ci.tmk.partenaire.yango.SyncEtatService;
import ci.tmk.partenaire.yango.YangoApiException;
import ci.tmk.partenaire.yango.YangoFleetClient;
import ci.tmk.partenaire.yango.YangoProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Synchronisation rejouable (upsert par {@code yango_driver_id}) des profils chauffeurs du parc.
 */
@Service
public class SynchronisationChauffeurs {

    private static final Logger LOG = LoggerFactory.getLogger(SynchronisationChauffeurs.class);
    private static final String LICENCIE = "fired";

    public record Bilan(int lus, int crees, int modifies, int licencies) {
    }

    private record Existant(UUID id, String workStatus) {
    }

    private final YangoFleetClient client;
    private final SyncEtatService syncEtat;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher evenements;
    private final YangoProperties.Synchronisation conf;
    private final Clock horloge;

    SynchronisationChauffeurs(YangoFleetClient client, SyncEtatService syncEtat, JdbcClient jdbc,
                              TransactionTemplate transaction, ApplicationEventPublisher evenements,
                              YangoProperties proprietes, Clock horloge) {
        this.client = client;
        this.syncEtat = syncEtat;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.evenements = evenements;
        this.conf = proprietes.synchronisation();
        this.horloge = horloge;
    }

    /**
     * @param complete {@code true} : tout le parc (nuit) ; {@code false} : profils modifiés depuis la dernière
     *                 fenêtre, avec un chevauchement de sécurité
     */
    public Bilan synchroniser(boolean complete) {
        Instant fin = horloge.instant();
        SyncEtat etat = syncEtat.lire(FluxSync.CHAUFFEURS);
        Instant debut = complete || etat.fenetreFin() == null ? null : etat.fenetreFin().minus(conf.chevauchement());
        OffsetDateTime majDepuis = debut == null ? null : debut.atOffset(java.time.ZoneOffset.UTC);

        int lus = 0;
        int crees = 0;
        int modifies = 0;
        int licencies = 0;
        try {
            int offset = 0;
            while (true) {
                PageProfilsChauffeurs page = client.listerProfilsChauffeurs(
                        new RequeteProfilsChauffeurs(majDepuis, conf.taillePageProfils(), offset));
                for (ProfilChauffeurYango profil : page.profils()) {
                    Resultat resultat = transaction.execute(s -> enregistrer(profil));
                    lus++;
                    if (resultat == Resultat.CREE) {
                        crees++;
                    } else {
                        modifies++;
                    }
                    if (resultat == Resultat.LICENCIE) {
                        licencies++;
                    }
                }
                offset += page.profils().size();
                if (page.profils().size() < conf.taillePageProfils() || offset >= page.total()) {
                    break;
                }
            }
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.CHAUFFEURS, e.getMessage());
            LOG.warn("Synchronisation des chauffeurs interrompue après {} profils : {}", lus, e.getMessage());
            throw e;
        }
        syncEtat.enregistrerSucces(FluxSync.CHAUFFEURS, debut, fin, null);
        Bilan bilan = new Bilan(lus, crees, modifies, licencies);
        LOG.info("Synchronisation des chauffeurs ({}) : {}", complete ? "complète" : "incrémentale", bilan);
        return bilan;
    }

    private enum Resultat { CREE, MODIFIE, LICENCIE }

    private Resultat enregistrer(ProfilChauffeurYango profil) {
        Optional<Existant> existant = jdbc.sql("""
                        SELECT id, work_status_yango FROM chauffeur WHERE yango_driver_id = :yangoId FOR UPDATE
                        """)
                .param("yangoId", profil.yangoDriverId())
                .query((rs, i) -> new Existant(rs.getObject("id", UUID.class), rs.getString("work_status_yango")))
                .optional();

        Timestamp maintenant = Timestamp.from(horloge.instant());
        UUID id;
        boolean changementStatut;
        if (existant.isEmpty()) {
            id = jdbc.sql("""
                            INSERT INTO chauffeur (yango_driver_id, nom, prenom, telephone, permis_normalise,
                                work_status_yango, work_status_depuis, current_status_yango, work_rule_id,
                                solde_yango, limite_solde_yango, date_inscription, cree_yango_le, maj_yango_le)
                            VALUES (:yangoId, :nom, :prenom, :telephone, :permis, :workStatus, :maintenant,
                                :currentStatus, :workRuleId, :solde, :limite, :creeYango, :creeYango, :majYango)
                            RETURNING id
                            """)
                    .params(parametres(profil, maintenant))
                    .query(UUID.class).single();
            changementStatut = true;
        } else {
            id = existant.get().id();
            changementStatut = !java.util.Objects.equals(existant.get().workStatus(), profil.workStatus());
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
                    .params(parametres(profil, maintenant))
                    .param("id", id)
                    .update();
        }
        enregistrerVehicule(id, profil.vehicule());

        if (changementStatut && LICENCIE.equals(profil.workStatus())) {
            evenements.publishEvent(new ChauffeurLicencie(id, profil.yangoDriverId()));
            return Resultat.LICENCIE;
        }
        return existant.isEmpty() ? Resultat.CREE : Resultat.MODIFIE;
    }

    private void enregistrerVehicule(UUID chauffeurId, ProfilChauffeurYango.VehiculeYango vehicule) {
        if (vehicule == null) {
            return;
        }
        jdbc.sql("""
                        INSERT INTO vehicule (chauffeur_id, yango_car_id, immatriculation, marque, modele)
                        VALUES (:chauffeurId, :carId, :immatriculation, :marque, :modele)
                        ON CONFLICT (yango_car_id) DO UPDATE
                           SET chauffeur_id = EXCLUDED.chauffeur_id, immatriculation = EXCLUDED.immatriculation,
                               marque = EXCLUDED.marque, modele = EXCLUDED.modele
                        """)
                .param("chauffeurId", chauffeurId)
                .param("carId", vehicule.yangoCarId())
                .param("immatriculation", vehicule.immatriculation())
                .param("marque", vehicule.marque())
                .param("modele", vehicule.modele())
                .update();
    }

    private static java.util.Map<String, Object> parametres(ProfilChauffeurYango profil, Timestamp maintenant) {
        var p = new java.util.HashMap<String, Object>();
        p.put("yangoId", profil.yangoDriverId());
        p.put("nom", profil.nom());
        p.put("prenom", profil.prenom());
        p.put("telephone", profil.telephones().isEmpty() ? null : normaliserTelephone(profil.telephones().getFirst()));
        p.put("permis", profil.permisNormalise());
        p.put("workStatus", profil.workStatus());
        p.put("maintenant", maintenant);
        p.put("currentStatus", profil.currentStatus());
        p.put("workRuleId", profil.workRuleId());
        p.put("solde", profil.solde());
        p.put("limite", profil.limiteSolde());
        p.put("creeYango", profil.creeLe() == null ? null : Timestamp.from(profil.creeLe().toInstant()));
        p.put("majYango", profil.majLe() == null ? null : Timestamp.from(profil.majLe().toInstant()));
        return p;
    }

    static String normaliserTelephone(String telephone) {
        String chiffres = telephone.replaceAll("[^0-9+]", "");
        return chiffres.isEmpty() ? null : chiffres;
    }
}
