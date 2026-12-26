package ci.tmk.partenaire.interfaces.rest.auth.mapper;

import java.time.Instant;

import ci.tmk.partenaire.application.domain.auth.DemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.domain.auth.ResultatConnexion;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.ConnexionAValiderResponse;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.DemandeConnexionResponse;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.SessionAppareilResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.JetonsResponse;

public final class AuthRestMapper {

    private AuthRestMapper() {
    }

    public static JetonsResponse versReponse(Jetons j) {
        return new JetonsResponse(j.jetonAcces(), j.jetonRafraichissement(), j.expireDans(),
                j.rafraichissementExpireDans(), j.jetonAppareil());
    }

    /** Session ouverte (200) ou demande en attente de validation (202). */
    public static ResponseEntity<Object> versReponse(ResultatConnexion resultat) {
        return switch (resultat) {
            case ResultatConnexion.Ouverte o -> ResponseEntity.ok(versReponse(o.jetons()));
            case ResultatConnexion.EnAttente e -> ResponseEntity.status(HttpStatus.ACCEPTED).body(
                    new DemandeConnexionResponse(e.demandeId(), e.jetonSuivi(), e.valideur().type().name(),
                            e.valideur().nom(), e.expireLe(), e.motif().name()));
        };
    }

    public static ConnexionAValiderResponse versReponse(DemandeConnexion d) {
        return new ConnexionAValiderResponse(d.id(), d.nomDemandeur(), Telephones.masquer(d.telephone()),
                d.roleDemandeur(), d.appareil(), d.creeLe(), d.expireLe(), d.motif().name());
    }

    public static SessionAppareilResponse versReponse(SessionAppareil s, Instant maintenant) {
        return new SessionAppareilResponse(s.id(), s.appareil(), s.active(maintenant), s.creeLe(), s.utiliseeLe(),
                s.expireLe(), s.revoqueeLe(), s.motifRevocation() == null ? null : s.motifRevocation().name(),
                s.revoqueePar());
    }
}
