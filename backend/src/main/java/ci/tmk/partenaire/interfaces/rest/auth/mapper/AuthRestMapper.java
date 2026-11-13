package ci.tmk.partenaire.interfaces.rest.auth.mapper;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.JetonsResponse;

public final class AuthRestMapper {

    private AuthRestMapper() {
    }

    public static JetonsResponse versReponse(Jetons j) {
        return new JetonsResponse(j.jetonAcces(), j.jetonRafraichissement(), j.expireDans(),
                j.rafraichissementExpireDans());
    }
}
