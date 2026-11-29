package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.prospection.DemandeVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.DemandeVehiculeRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.RechercheVehiculeService;

/**
 * Nouveaux véhicules demandés par les prospecteurs non autorisés à créer sans validation (ADR 0025) : la demande
 * est enregistrée et la gestion alertée ; acceptée, le véhicule est créé chez Yango et lié au chauffeur
 * ({@link GererVehiculesParcUseCase}) ; refusée, avec un motif. Aucun appel à Yango avant l'acceptation.
 */
public class DemandesVehiculeUseCase {

    private final DemandeVehiculeRepository demandes;
    private final RechercheVehiculeService recherche;
    private final GererVehiculesParcUseCase parc;
    private final NotificationService notifications;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public DemandesVehiculeUseCase(DemandeVehiculeRepository demandes, RechercheVehiculeService recherche,
                                   GererVehiculesParcUseCase parc, NotificationService notifications,
                                   AuditRepository audit, ExecuteurTransactionnel transaction, Clock horloge) {
        this.demandes = demandes;
        this.recherche = recherche;
        this.parc = parc;
        this.notifications = notifications;
        this.audit = audit;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public DemandeVehicule demander(UUID prospecteurId, String prospecteurNom, UUID inscriptionId, UUID chauffeurId,
                                    String chauffeurNom, VehiculeACreer saisie) {
        VehiculeACreer v = VehiculeACreer.saisi(saisie.marque(), saisie.modele(), saisie.annee(), saisie.couleur(),
                saisie.immatriculation(), saisie.boite(), Year.now(horloge.withZone(Horaires.FUSEAU_METIER)));
        recherche.parPlaque(v.immatriculation()).ifPresent(x -> {
            throw new ExceptionMetier("VEHICULE_EXISTANT",
                    "Ce véhicule est déjà dans le parc : affectez-le au chauffeur par sa plaque.");
        });
        DemandeVehicule d = new DemandeVehicule(UUID.randomUUID(), prospecteurId, inscriptionId, chauffeurId, v,
                DemandeVehicule.Statut.EN_ATTENTE, horloge.instant(), null, null, null, null, chauffeurNom,
                prospecteurNom);
        transaction.executer(() -> {
            if (demandes.enAttentePourPlaque(v.immatriculation())) {
                throw new ExceptionMetier("DEMANDE_EN_COURS", "Une demande est déjà en attente pour cette plaque.");
            }
            demandes.inserer(d);
            notifications.alerter("VEHICULE_A_VALIDER", Map.of("prospecteur", prospecteurNom,
                    "immatriculation", v.immatriculation(), "libelle", v.libelle(), "chauffeur", chauffeurNom),
                    d.id().toString(), Roles.GESTIONNAIRE, Roles.ADMIN);
            audit.tracer("prospecteur:" + prospecteurId, "VEHICULE_DEMANDE", "demande_vehicule:" + d.id(), null,
                    Map.of("immatriculation", v.immatriculation(), "chauffeur", chauffeurId.toString()));
        });
        return d;
    }

    public List<DemandeVehicule> enAttente() {
        return transaction.executer(demandes::enAttente);
    }

    /** Demandes par statut (toutes si aucun), la plus récente d'abord ; en attente seules : la plus ancienne d'abord. */
    public List<DemandeVehicule> rechercher(Set<DemandeVehicule.Statut> statuts, int limite) {
        if (statuts != null && statuts.equals(Set.of(DemandeVehicule.Statut.EN_ATTENTE))) {
            return enAttente();
        }
        int borne = Math.min(Math.max(limite, 1), 500);
        return transaction.executer(() -> demandes.rechercher(statuts == null ? Set.of() : statuts, borne));
    }

    /** Crée le véhicule chez Yango et le lie au chauffeur ; un refus de Yango laisse la demande en attente. */
    public VehiculeParcYango accepter(UUID id, String par) {
        DemandeVehicule d = ouverte(id);
        VehiculeParcYango cree = parc.ajouter(d.vehicule(), d.chauffeurId(), par);
        transaction.executer(() -> demandes.decider(id, DemandeVehicule.Statut.ACCEPTEE, par, horloge.instant(), null,
                cree.yangoCarId()));
        return cree;
    }

    public void refuser(UUID id, String motif, String par) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif du refus est obligatoire");
        }
        transaction.executer(() -> {
            DemandeVehicule d = demandes.parIdVerrouille(id)
                    .orElseThrow(() -> new RessourceIntrouvableException("Demande de véhicule", id));
            if (d.statut() != DemandeVehicule.Statut.EN_ATTENTE) {
                throw new ExceptionMetier("DEMANDE_CLOSE", "Cette demande a déjà été traitée.");
            }
            demandes.decider(id, DemandeVehicule.Statut.REFUSEE, par, horloge.instant(), motif.strip(), null);
            audit.tracer(par, "VEHICULE_DEMANDE_REFUSE", "demande_vehicule:" + id, null, Map.of("motif", motif.strip()));
        });
    }

    private DemandeVehicule ouverte(UUID id) {
        DemandeVehicule d = transaction.executer(() -> demandes.parIdVerrouille(id))
                .orElseThrow(() -> new RessourceIntrouvableException("Demande de véhicule", id));
        if (d.statut() != DemandeVehicule.Statut.EN_ATTENTE) {
            throw new ExceptionMetier("DEMANDE_CLOSE", "Cette demande a déjà été traitée.");
        }
        return d;
    }
}
