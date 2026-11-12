package ci.tmk.partenaire.application.domain.comptabilite;

import java.util.List;

/** Publié par le contrôle nocturne quand la projection diverge du journal. */
public record EcartsSoldeDetectes(List<EcartSolde> ecarts) {
}
