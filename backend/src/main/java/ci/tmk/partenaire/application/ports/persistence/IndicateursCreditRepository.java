package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;

import ci.tmk.partenaire.application.domain.credit.DetteEnRetard;
import ci.tmk.partenaire.application.domain.credit.TableauDeBordCredit;

/** Modèle de lecture du recouvrement (section 4.6). */
public interface IndicateursCreditRepository {

    TableauDeBordCredit tableauDeBord(Instant maintenant);

    List<DetteEnRetard> dettesEnRetard(Instant maintenant, int limite);
}
