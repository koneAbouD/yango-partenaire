package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.ChangementNumeroATraiter;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.AncienNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Statut;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.ParametresChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.chauffeur.VerificationNumero;
import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChangementNumeroRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.AccesNumeroService;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import ci.tmk.partenaire.application.services.NumeroLibreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * La gestion traite un changement de numéro (ADR 0037) : elle appelle l'ancien numéro, se fait rappeler depuis le
 * nouveau et saisit celui que le chauffeur dicte ; il doit être celui de la demande, qu'elle ne voit pas.
 * <p>
 * Acceptation : la demande est réservée, Yango est modifié hors transaction, puis le numéro, les accès et la demande
 * sont écrits ensemble. Un échec chez Yango remet la demande à traiter ; le {@code PUT} est rejouable.
 */
public class TraiterChangementNumeroUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(TraiterChangementNumeroUseCase.class);

    private final ChangementNumeroRepository changements;
    private final ChauffeurRepository chauffeurs;
    private final ProspecteurRepository prospecteurs;
    private final ModifierChauffeurUseCase modification;
    private final AccesNumeroService acces;
    private final NumeroLibreService numeros;
    private final AlertesCompteService alertes;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final ParametresChangementNumero conf;
    private final Clock horloge;

    public TraiterChangementNumeroUseCase(ChangementNumeroRepository changements, ChauffeurRepository chauffeurs,
                                          ProspecteurRepository prospecteurs, ModifierChauffeurUseCase modification,
                                          AccesNumeroService acces, NumeroLibreService numeros,
                                          AlertesCompteService alertes,
                                          AuditRepository audit, ExecuteurTransactionnel transaction,
                                          ParametresChangementNumero conf, Clock horloge) {
        this.changements = changements;
        this.chauffeurs = chauffeurs;
        this.prospecteurs = prospecteurs;
        this.modification = modification;
        this.acces = acces;
        this.numeros = numeros;
        this.alertes = alertes;
        this.audit = audit;
        this.transaction = transaction;
        this.conf = conf;
        this.horloge = horloge;
    }

    public List<ChangementNumeroATraiter> aTraiter(String par, boolean administrateur) {
        Instant maintenant = horloge.instant();
        return transaction.executer(() -> changements.ouvertes(maintenant).stream()
                .map(d -> new ChangementNumeroATraiter(d, chauffeur(d.chauffeurId()).nomComplet(),
                        prospecteurs.findByTelephone(d.ancienTelephone()).isPresent(),
                        conf.essaisMax() - d.essais(), d.secondePersonneRequise(par, administrateur)))
                .toList());
    }

    /** @param administrateur peut accepter une demande qu'il a lui-même créée */
    public void accepter(UUID id, VerificationNumero v, String par, boolean administrateur) {
        String motif = texte(v.motif());
        if (v.ancienNumero() == AncienNumero.INJOIGNABLE && (!v.identiteVerifiee() || motif == null)) {
            throw new ExceptionMetier("IDENTITE_A_VERIFIER", "Ancien numéro injoignable : contrôlez le permis et la "
                    + "date de naissance du chauffeur, et notez un motif.");
        }
        Reservation r = transaction.executer(() -> reserver(id, v, motif, par, administrateur));
        if (r.refus() != null) {
            throw r.refus();
        }
        DemandeChangementNumero d = r.demande();
        try {
            modification.changerTelephone(d.chauffeurId(), d.nouveauTelephone(), par, () -> terminer(d, r.le(), v, par));
        } catch (RuntimeException e) {
            LOG.warn("Changement de numéro {} non abouti : {}", d.id(), e.getMessage());
            transaction.executer(() -> changements.remettreEnAttente(d.id(), r.le()));
            throw e;
        }
    }

    public void refuser(UUID id, String motifSaisi, String par) {
        String motif = texte(motifSaisi);
        if (motif == null) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Indiquez le motif du refus : le chauffeur le verra.");
        }
        Instant maintenant = horloge.instant();
        transaction.executer(() -> refuser(ouverte(id, maintenant), motif, maintenant, par));
    }

    /** Un essai manqué doit être enregistré avant le refus, d'où ce résultat. */
    private record Reservation(DemandeChangementNumero demande, Instant le, ExceptionMetier refus) {
    }

    private Reservation reserver(UUID id, VerificationNumero v, String motif, String par, boolean administrateur) {
        // Précision de la base : cette date identifie la réservation.
        Instant maintenant = horloge.instant().truncatedTo(ChronoUnit.MICROS);
        DemandeChangementNumero d = ouverte(id, maintenant);
        if (d.secondePersonneRequise(par, administrateur)) {
            throw new ExceptionMetier("SECONDE_PERSONNE_REQUISE",
                    "Vous avez créé cette demande : un autre gestionnaire ou un administrateur doit la vérifier.");
        }
        FicheChauffeur c = chauffeur(d.chauffeurId());
        numeros.verifierChauffeur(c);
        String actuel = c.telephone();
        if (!d.ancienTelephone().equals(actuel) && !d.nouveauTelephone().equals(actuel)) {
            throw new ExceptionMetier("DEMANDE_OBSOLETE",
                    "Le numéro du chauffeur a changé depuis cette demande : refusez-la, puis recommencez.");
        }
        if (!d.nouveauTelephone().equals(Telephones.normaliserIvoirien(v.numeroDicte()))) {
            int essais = d.essais() + 1;
            changements.enregistrerEssai(d.id(), essais);
            audit.tracer(par, "NUMERO_NON_CONFORME", "changement_numero:" + d.id(), null, Map.of("essais", essais));
            if (essais >= conf.essaisMax()) {
                refuser(d, "le numéro dicté ne correspond pas à la demande", maintenant, par);
                return new Reservation(d, maintenant, new ExceptionMetier("DEMANDE_REFUSEE",
                        "Trop de numéros non conformes : la demande est refusée."));
            }
            int reste = conf.essaisMax() - essais;
            return new Reservation(d, maintenant, new ExceptionMetier("NUMERO_NON_CONFORME",
                    "Ce numéro n'est pas celui de la demande. Faites-le répéter (" + reste
                            + (reste > 1 ? " essais restants)." : " essai restant).")));
        }
        numeros.verifierNumero(d.chauffeurId(), d.nouveauTelephone());
        changements.mettreEnCours(d.id(), v.ancienNumero(), motif, maintenant, par);
        return new Reservation(d, maintenant, null);
    }

    /** Dans la transaction qui écrit le nouveau numéro sur la fiche. */
    private void terminer(DemandeChangementNumero d, Instant reserveeLe, VerificationNumero v, String par) {
        // Reprise par un autre, refusée ou annulée pendant l'appel à Yango : cette acceptation n'a plus cours.
        changements.parIdVerrouille(d.id())
                .filter(x -> x.statut() == Statut.EN_COURS && reserveeLe.equals(x.traiteLe()))
                .orElseThrow(() -> new ExceptionMetier("DEMANDE_CLOSE",
                        "Cette demande a été traitée entre-temps. Rechargez la liste."));
        prospecteurs.findByTelephone(d.ancienTelephone())
                .ifPresent(p -> prospecteurs.modifierTelephone(p.id(), d.nouveauTelephone()));
        acces.transferer(d.ancienTelephone(), d.nouveauTelephone(), d.appareilId(), par);
        changements.changerStatut(d.id(), Statut.ACCEPTEE, horloge.instant(), par, null);
        alertes.numeroChange(chauffeur(d.chauffeurId()), d.id().toString());
        Map<String, Object> trace = new LinkedHashMap<>(DemanderChangementNumeroUseCase.trace(d));
        trace.put("ancienNumero", v.ancienNumero().name());
        trace.put("identiteVerifiee", v.identiteVerifiee());
        audit.tracer(par, "NUMERO_CHANGE", "changement_numero:" + d.id(), null, trace);
    }

    private void refuser(DemandeChangementNumero d, String motif, Instant maintenant, String par) {
        changements.changerStatut(d.id(), Statut.REFUSEE, maintenant, par, motif);
        alertes.numeroRefuse(chauffeur(d.chauffeurId()), motif, d.id().toString());
        audit.tracer(par, "NUMERO_REFUSE", "changement_numero:" + d.id(), null,
                DemanderChangementNumeroUseCase.trace(d));
    }

    private DemandeChangementNumero ouverte(UUID id, Instant maintenant) {
        DemandeChangementNumero d = changements.parIdVerrouille(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Changement de numéro", id));
        if (d.expiree(maintenant)) {
            throw new ExceptionMetier("DEMANDE_CLOSE", "Cette demande a expiré.");
        }
        if (d.statut() == Statut.EN_COURS && !d.interrompue(maintenant, conf.repriseApres())) {
            throw new ExceptionMetier("DEMANDE_EN_COURS", "Ce changement est déjà en cours d'enregistrement.");
        }
        if (d.statut() != Statut.EN_ATTENTE && d.statut() != Statut.EN_COURS) {
            throw new ExceptionMetier("DEMANDE_CLOSE", "Cette demande a déjà été traitée ou annulée.");
        }
        return d;
    }

    private FicheChauffeur chauffeur(UUID id) {
        return chauffeurs.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", id));
    }

    private static String texte(String saisie) {
        String propre = Saisies.nettoyer(saisie);
        return propre == null || propre.isEmpty() ? null : propre;
    }
}
