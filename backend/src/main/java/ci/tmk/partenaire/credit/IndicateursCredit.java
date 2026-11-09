package ci.tmk.partenaire.credit;

import java.util.List;

public interface IndicateursCredit {

    TableauDeBordCredit tableauDeBord();

    List<DetteEnRetard> dettesEnRetard(int limite);
}
