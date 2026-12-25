package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.RegleModificationChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.prospection.IdentiteChiffree;
import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.AccesNumeroService;
import ci.tmk.partenaire.application.services.IdentiteService;

/**
 * Modification de l'identité d'un chauffeur (ADR 0026) : noms, téléphone, permis et dates.
 * <ul>
 *   <li>par le prospecteur, sur ses propres dossiers, tant que le profil n'est pas créé chez Yango puis pendant
 *   un délai après sa création ;</li>
 *   <li>par la gestion, sans délai, sur un dossier ou sur la fiche de tout chauffeur du parc.</li>
 * </ul>
 * Profil pas encore créé : seule la base change (la création reprendra les nouvelles valeurs). Profil créé : Yango
 * d'abord, hors transaction ({@code GET} puis {@code PUT driver-profile}), puis la base ; un refus de Yango ne change
 * rien. Aucun argent en jeu : appel direct, l'utilisateur attend la réponse.
 */
public class ModifierChauffeurUseCase {

    private final InscriptionRepository inscriptions;
    private final ChauffeurRepository chauffeurs;
    private final IdentiteService identites;
    private final YangoFleetClient yango;
    private final ExecuteurTransactionnel transaction;
    private final AuditRepository audit;
    private final Clock horloge;
    private final Duration delaiProspecteur;
    private final AccesNumeroService acces;

    public ModifierChauffeurUseCase(InscriptionRepository inscriptions, ChauffeurRepository chauffeurs,
                                    IdentiteService identites, YangoFleetClient yango,
                                    ExecuteurTransactionnel transaction, AuditRepository audit, Clock horloge,
                                    Duration delaiProspecteur, AccesNumeroService acces) {
        this.inscriptions = inscriptions;
        this.chauffeurs = chauffeurs;
        this.identites = identites;
        this.yango = yango;
        this.transaction = transaction;
        this.audit = audit;
        this.horloge = horloge;
        this.delaiProspecteur = delaiProspecteur;
        this.acces = acces;
    }

    /** Le prospecteur peut-il modifier ce dossier maintenant ? (Pas pendant l'envoi du profil ni après le délai.) */
    public boolean modifiableParProspecteur(InscriptionProspect i) {
        boolean statutModifiable = switch (i.statut()) {
            case SOUMISE, ECHEC_CREATION, CREEE -> true;
            default -> false;
        };
        Instant limite = RegleModificationChauffeur.limiteProspecteur(i.profilCreeLe(), delaiProspecteur);
        return statutModifiable && (limite == null || horloge.instant().isBefore(limite));
    }

    /** Fin du délai du prospecteur, une fois le profil créé et tant que le dossier est modifiable ; sinon {@code null}. */
    public Instant modifiableParProspecteurJusqua(InscriptionProspect i) {
        return modifiableParProspecteur(i)
                ? RegleModificationChauffeur.limiteProspecteur(i.profilCreeLe(), delaiProspecteur) : null;
    }

    public Duration delaiProspecteur() {
        return delaiProspecteur;
    }

    public InscriptionProspect parProspecteur(UUID prospecteurId, UUID inscriptionId, ModificationChauffeur saisie,
                                              String par) {
        InscriptionProspect i = transaction.executer(() -> inscriptions.findById(inscriptionId))
                .filter(d -> Objects.equals(d.prospecteurId(), prospecteurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", inscriptionId));
        RegleModificationChauffeur.verifierDelaiProspecteur(i.profilCreeLe(), delaiProspecteur, horloge.instant());
        return modifierDossier(i, saisie, par, Telephone.CORRECTION, null);
    }

    /** Gestion : un dossier, quel que soit son âge. */
    public InscriptionProspect dossierParGestion(UUID inscriptionId, ModificationChauffeur saisie, String par) {
        InscriptionProspect i = transaction.executer(() -> inscriptions.findById(inscriptionId))
                .orElseThrow(() -> new RessourceIntrouvableException("Inscription", inscriptionId));
        return modifierDossier(i, saisie, par, Telephone.PAR_DEMANDE, null);
    }

    /**
     * Gestion : la fiche d'un chauffeur du parc. Un chauffeur créé par un dossier se modifie par ce dossier (il
     * garde l'identité chiffrée à jour) ; un chauffeur importé de Yango, par sa seule fiche.
     */
    public FicheChauffeur chauffeurParGestion(UUID chauffeurId, ModificationChauffeur saisie, String par) {
        return modifierProfil(chauffeurId, saisie, par, Telephone.PAR_DEMANDE, null);
    }

    /**
     * Changement de numéro vérifié (ADR 0037) : Yango, puis la base. {@code dansLaTransaction} s'exécute avec
     * l'écriture du numéro : elle réussit ou échoue avec lui.
     */
    public void changerTelephone(UUID chauffeurId, String telephone, String par, Runnable dansLaTransaction) {
        modifierProfil(chauffeurId, new ModificationChauffeur(null, null, telephone, null, null, null, null, null,
                null), par, Telephone.VERIFIE, dansLaTransaction);
    }

    /** Ce qu'un appel a le droit de faire du téléphone d'un profil déjà créé chez Yango. */
    private enum Telephone {
        /** Faute de frappe rattrapée par le prospecteur dans son délai. */
        CORRECTION,
        /** Refusé ici : la gestion passe par une demande de changement de numéro. */
        PAR_DEMANDE,
        VERIFIE
    }

    private static void verifierTelephone(ModificationChauffeur changements, Telephone droit) {
        if (changements.telephone() != null && droit == Telephone.PAR_DEMANDE) {
            throw new ExceptionMetier("TELEPHONE_PAR_DEMANDE",
                    "Le numéro sert à se connecter : utilisez « Changer de numéro » sur la fiche du chauffeur.");
        }
    }

    /** Numéro déjà à jour (synchronisation passée entre-temps) : il reste à clore le changement. */
    private void terminerSansModification(Runnable dansLaTransaction) {
        if (dansLaTransaction != null) {
            transaction.executer(dansLaTransaction);
        }
    }

    private void apresEcriture(String ancien, ModificationChauffeur changements, String par,
                               Runnable dansLaTransaction) {
        if (dansLaTransaction != null) {
            dansLaTransaction.run();
        } else if (changements.telephone() != null) {
            acces.changer(ancien, changements.telephone(), par);
        }
    }

    private FicheChauffeur modifierProfil(UUID chauffeurId, ModificationChauffeur saisie, String par,
                                          Telephone droit, Runnable dansLaTransaction) {
        FicheChauffeur fiche = transaction.executer(() -> chauffeurs.findById(chauffeurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", chauffeurId));
        var dossier = transaction.executer(() -> inscriptions.findByChauffeur(chauffeurId))
                .filter(d -> d.statut() == StatutInscription.CREEE);
        if (dossier.isPresent()) {
            modifierDossier(dossier.get(), saisie, par, droit, dansLaTransaction);
        } else {
            modifierFiche(fiche, saisie, par, droit, dansLaTransaction);
        }
        return transaction.executer(() -> chauffeurs.findById(chauffeurId)).orElseThrow();
    }

    private InscriptionProspect modifierDossier(InscriptionProspect i, ModificationChauffeur saisie, String par,
                                                Telephone droit, Runnable dansLaTransaction) {
        boolean chezYango = RegleModificationChauffeur.exigeYango(i.statut());
        IdentiteDechiffree clair = transaction.executer(
                () -> identites.devoiler(inscriptions.identite(i.id()).orElseThrow()));
        IdentiteChauffeur avant = new IdentiteChauffeur(i.prenom(), i.nom(), clair.telephone(), clair.numeroPermis(),
                i.permisPays(), i.permisDelivreLe(), i.permisExpireLe(), i.dateNaissance(), i.conduitDepuis());
        ModificationChauffeur changements = normaliser(saisie).differenceAvec(avant);
        if (changements.vide()) {
            terminerSansModification(dansLaTransaction);
            return i;
        }
        if (chezYango) {
            verifierTelephone(changements, droit);
        }
        IdentiteChauffeur apres = avant.avec(changements);
        RegleModificationChauffeur.verifierDates(apres, aujourdhui());
        IdentiteChiffree chiffree = identites.proteger(apres.telephone(), apres.numeroPermis(), clair.numeroPiece());
        verifierDoublons(changements, i.id(), i.chauffeurId());

        FicheChauffeur fiche = null;
        if (chezYango) {
            fiche = transaction.executer(() -> chauffeurs.findById(i.chauffeurId())).orElse(null);
            if (fiche == null || fiche.yangoDriverId() == null) {
                throw new ExceptionMetier("PROFIL_NON_CREE", "Le profil Yango de ce chauffeur est introuvable.");
            }
            envoyerAYango(fiche.yangoDriverId(), changements);
        }
        FicheChauffeur ficheLiee = fiche;
        transaction.executer(() -> {
            InscriptionProspect verrou = inscriptions.findByIdPourMiseAJour(i.id()).orElseThrow();
            if (verrou.statut() != i.statut()) {
                throw new ExceptionMetier("DOSSIER_MODIFIE",
                        "Le dossier a changé pendant la modification : rechargez-le et réessayez.");
            }
            inscriptions.modifierIdentite(i.id(), apres, chiffree);
            UUID chauffeurId = ficheLiee != null ? ficheLiee.id() : i.chauffeurId();
            if (chauffeurId != null) {
                chauffeurs.modifierIdentite(chauffeurId, apres.prenom(), apres.nom(), apres.telephone(),
                        IdentiteService.normaliserNumero(apres.numeroPermis()));
            }
            audit.tracer(par, "CHAUFFEUR_MODIFIE", "inscription:" + i.id(), trace(avant, changements, null),
                    trace(apres, changements, chezYango));
            apresEcriture(clair.telephone(), changements, par, dansLaTransaction);
        });
        return transaction.executer(() -> inscriptions.findById(i.id())).orElseThrow();
    }

    private void modifierFiche(FicheChauffeur fiche, ModificationChauffeur saisie, String par, Telephone droit,
                               Runnable dansLaTransaction) {
        if (fiche.yangoDriverId() == null) {
            throw new ExceptionMetier("PROFIL_NON_CREE", "Ce chauffeur n'a pas de profil chez Yango.");
        }
        String permis = transaction.executer(() -> chauffeurs.permisDe(fiche.id())).orElse(null);
        // Permis et dates d'un chauffeur importé ne sont pas connus ici : une saisie est envoyée telle quelle.
        IdentiteChauffeur avant = new IdentiteChauffeur(fiche.prenom(), fiche.nom(), fiche.telephone(), permis, null,
                null, null, null, null);
        ModificationChauffeur changements = normaliser(saisie).differenceAvec(avant);
        if (changements.vide()) {
            terminerSansModification(dansLaTransaction);
            return;
        }
        verifierTelephone(changements, droit);
        IdentiteChauffeur apres = avant.avec(changements);
        RegleModificationChauffeur.verifierDates(apres, aujourdhui());
        verifierDoublons(changements, null, fiche.id());
        envoyerAYango(fiche.yangoDriverId(), changements);
        transaction.executer(() -> {
            chauffeurs.modifierIdentite(fiche.id(), apres.prenom(), apres.nom(), apres.telephone(),
                    changements.numeroPermis());
            audit.tracer(par, "CHAUFFEUR_MODIFIE", "chauffeur:" + fiche.id(), trace(avant, changements, null),
                    trace(apres, changements, true));
            apresEcriture(fiche.telephone(), changements, par, dansLaTransaction);
        });
    }

    /** Téléphone et permis déjà portés par un autre chauffeur ou un autre dossier vivant : Yango les refuserait. */
    private void verifierDoublons(ModificationChauffeur changements, UUID dossierId, UUID chauffeurId) {
        if (changements.telephone() == null && changements.numeroPermis() == null) {
            return;
        }
        transaction.executer(() -> {
            if (chauffeurs.autreChauffeurAvec(changements.telephone(), changements.numeroPermis(), chauffeurId)
                    .isPresent()) {
                throw new ExceptionMetier("DOUBLON_PARC", "Ce téléphone ou ce permis est déjà celui d'un autre chauffeur du parc");
            }
            String eTel = changements.telephone() == null ? null : identites.empreinteTelephone(changements.telephone());
            String ePermis = changements.numeroPermis() == null ? null
                    : identites.empreintePermis(changements.numeroPermis());
            if (inscriptions.autreDossierVivant(eTel, ePermis, dossierId).isPresent()) {
                throw new ExceptionMetier("DOUBLON_INSCRIPTION",
                        "Ce téléphone ou ce permis figure déjà sur un autre dossier en cours");
            }
        });
    }

    private void envoyerAYango(String yangoDriverId, ModificationChauffeur changements) {
        try {
            yango.modifierProfilChauffeur(yangoDriverId, changements);
        } catch (SaisieManuelleRequiseException e) {
            throw new ExceptionMetier("MODIFICATION_MANUELLE",
                    "La modification d'un chauffeur se fait pour le moment dans le Control room de Yango.");
        } catch (YangoApiException e) {
            throw e.transitoire()
                    ? new ExceptionMetier("YANGO_INDISPONIBLE", "Yango ne répond pas. Réessayez dans quelques minutes.")
                    : new ExceptionMetier("MODIFICATION_REFUSEE", "Yango a refusé la modification : " + e.getMessage());
        }
    }

    /** Normalise la saisie ; un texte vide vaut « inchangé ». */
    private static ModificationChauffeur normaliser(ModificationChauffeur s) {
        String prenom = texte(s.prenom());
        String nom = texte(s.nom());
        String telephone = texte(s.telephone()) == null ? null : IdentiteService.telephoneValide(s.telephone());
        String permis = texte(s.numeroPermis()) == null ? null : IdentiteService.normaliserNumero(s.numeroPermis());
        if (permis != null && permis.isEmpty()) {
            throw new ExceptionMetier("IDENTITE_INCOMPLETE", "Numéro de permis invalide");
        }
        String pays = texte(s.permisPays()) == null ? null : s.permisPays().strip().toLowerCase(Locale.ROOT);
        return new ModificationChauffeur(prenom, nom, telephone, permis, pays, s.permisDelivreLe(),
                s.permisExpireLe(), s.dateNaissance(), s.conduitDepuis());
    }

    private static String texte(String saisie) {
        String propre = Saisies.nettoyer(saisie);
        return propre == null || propre.isEmpty() ? null : propre;
    }

    /** Champs modifiés pour l'audit : noms et dates en clair, téléphone masqué, permis jamais. */
    private static Map<String, Object> trace(IdentiteChauffeur identite, ModificationChauffeur changements,
                                             Boolean yango) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("champs", changements.champs());
        if (changements.prenom() != null || changements.nom() != null) {
            t.put("nom", ((identite.prenom() == null ? "" : identite.prenom()) + " "
                    + (identite.nom() == null ? "" : identite.nom())).trim());
        }
        if (changements.telephone() != null && identite.telephone() != null) {
            t.put("telephone", Telephones.masquer(identite.telephone()));
        }
        if (changements.permisExpireLe() != null && identite.permisExpireLe() != null) {
            t.put("permisExpireLe", identite.permisExpireLe().toString());
        }
        if (yango != null) {
            t.put("yango", yango);
        }
        return t;
    }

    private LocalDate aujourdhui() {
        return LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER));
    }
}
