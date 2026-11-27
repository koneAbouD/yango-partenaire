package ci.tmk.partenaire.interfaces.rest.chauffeur.mapper;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import ci.tmk.partenaire.application.domain.activite.ActiviteJour;
import ci.tmk.partenaire.application.domain.chauffeur.ChangementVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.credit.Remboursement;
import ci.tmk.partenaire.application.domain.credit.SituationChauffeur;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.ActiviteJourResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.ChangementVehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.FicheChauffeurResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.RemboursementResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.SituationResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.VehiculeResponse;

public final class ChauffeurRestMapper {

    private ChauffeurRestMapper() {
    }

    public static FicheChauffeurResponse versReponse(FicheChauffeur c) {
        return new FicheChauffeurResponse(c.id(), c.yangoDriverId(), c.prenom(), c.nom(), c.telephone(),
                c.statut().name(), c.workStatusYango(), c.workStatusDepuis(), c.currentStatusYango(), c.workRuleId(),
                c.soldeYango(), c.limiteSoldeYango(), c.niveau(), c.plafondPersonnalise(), c.retenueAutorisee(),
                c.prospecteurId(), c.parrainId(), c.majYangoLe());
    }

    public static ChangementVehiculeResponse versReponse(ChangementVehicule c) {
        return new ChangementVehiculeResponse(c.date(),
                c.ancien() == null ? null : c.ancien().immatriculation(), libelle(c.ancien()),
                c.nouveau() == null ? null : c.nouveau().immatriculation(), libelle(c.nouveau()),
                c.origine().name());
    }

    /** « Toyota Corolla », ou {@code null} sans marque ni modèle. */
    private static String libelle(Vehicule v) {
        if (v == null) {
            return null;
        }
        String texte = Stream.of(v.marque(), v.modele()).filter(t -> t != null && !t.isBlank())
                .collect(Collectors.joining(" "));
        return texte.isEmpty() ? null : texte;
    }

    public static VehiculeResponse versReponse(Vehicule v) {
        return new VehiculeResponse(v.immatriculation(), v.marque(), v.modele());
    }

    public static SituationResponse versReponse(SituationChauffeur s) {
        return new SituationResponse(s.chauffeurId(), s.nom(), s.niveau(), s.plafond(), s.encours(), s.enAttente(),
                s.creditDisponible(), s.prochaineEcheance(), s.montantProchaineEcheance(),
                s.retenueAutomatiqueActive(), s.soldeYango(), s.points(), s.motifsBlocage());
    }

    public static RemboursementResponse versReponse(Remboursement r) {
        return new RemboursementResponse(r.id(), r.chauffeurId(), r.montant(), r.canal().name(), r.reference(),
                r.encaissePar(), r.date());
    }

    public static ActiviteJourResponse versReponse(ActiviteJour a) {
        return new ActiviteJourResponse(a.chauffeurId(), a.date(), a.coursesTerminees(), a.annulees(),
                a.heuresConnexion(), a.revenuBrut(), a.margePartenaire());
    }
}
