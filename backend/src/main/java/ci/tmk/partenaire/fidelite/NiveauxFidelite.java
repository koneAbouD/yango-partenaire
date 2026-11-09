package ci.tmk.partenaire.fidelite;

import java.util.List;

public interface NiveauxFidelite {

    ParametresNiveau parametres(String code);

    List<ParametresNiveau> tous();
}
