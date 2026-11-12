package ci.tmk.partenaire.interfaces.rest.prospection.mapper;

import java.util.List;

import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.GainsProspecteur;
import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.domain.prospection.Releve;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.InscriptionRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.DocumentResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.GainsResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.IdentiteResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.InscriptionResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ProspecteurResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ReleveResponse;

public final class ProspectionRestMapper {

    private ProspectionRestMapper() {
    }

    public static NouvelleInscription versDomaine(InscriptionRequest r) {
        return new NouvelleInscription(r.id(), r.prenom(), r.nom(), r.telephone(), r.numeroPermis(), r.numeroPiece(),
                r.permisPays(), r.permisDelivreLe(), r.permisExpireLe(), r.dateNaissance(), r.conduitDepuis(),
                r.latitude(), r.longitude(), r.appareilId(), r.saisieLe());
    }

    public static InscriptionResponse versReponse(InscriptionProspect i) {
        return new InscriptionResponse(i.id(), i.prospecteurId(), i.statut().name(), i.prenom(), i.nom(),
                i.telephoneMasque(), i.permisPays(), i.permisDelivreLe(), i.permisExpireLe(), i.latitude(),
                i.longitude(), i.saisieLe(), i.soumiseLe(), i.signauxFraude(), i.traiteePar(), i.traiteeLe(),
                i.motif(), i.erreurYango() == null || i.erreurYango().isEmpty() ? null : i.erreurYango(),
                i.chauffeurId(), i.profilCreeLe(), i.documents().stream().map(ProspectionRestMapper::versReponse).toList());
    }

    public static List<InscriptionResponse> versReponses(List<InscriptionProspect> inscriptions) {
        return inscriptions.stream().map(ProspectionRestMapper::versReponse).toList();
    }

    public static DocumentResponse versReponse(DocumentInscription d) {
        return new DocumentResponse(d.id(), d.type().name(), d.contentType(), d.taille(), d.latitude(), d.longitude(),
                d.prisLe());
    }

    public static IdentiteResponse versReponse(IdentiteDechiffree i) {
        return new IdentiteResponse(i.telephone(), i.numeroPermis(), i.numeroPiece());
    }

    public static ProspecteurResponse versReponse(Prospecteur p) {
        return new ProspecteurResponse(p.id(), p.nom(), p.telephone(), p.superviseurId(), p.statut(), p.type(), p.creeLe());
    }

    public static ReleveResponse versReponse(Releve r) {
        return new ReleveResponse(r.id(), r.prospecteurId(), r.mois(), r.total(), r.statut(), r.validePar(),
                r.canalPaiement(), r.reference(), r.payeLe(), r.calculeLe(),
                r.lignes().stream().map(l -> new ReleveResponse.Ligne(l.id(), l.chauffeurId(), l.type().name(),
                        l.montant(), l.moisReference(), l.baremeVersion(), l.detail())).toList());
    }

    public static GainsResponse versReponse(GainsProspecteur g) {
        return new GainsResponse(g.inscrits(), g.enValidation(), g.crees(), g.actives(), g.retenus(),
                g.activationsDuMois(), g.majorationPalier(), g.prochainPalierA(), g.estimationDuMois(),
                g.releves().stream().map(ProspectionRestMapper::versReponse).toList(),
                g.pipeline().stream().map(p -> new GainsResponse.Progression(versReponse(p.inscription()),
                        p.coursesFenetreActivation(), p.seuilActivation(), p.coursesFenetreRetention(),
                        p.seuilRetention(), p.active(), p.retenu())).toList());
    }
}
