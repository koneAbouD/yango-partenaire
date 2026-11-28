package ci.tmk.partenaire.application.ports.validation;

import java.util.List;

/** Validation d'un document JSON contre un schéma embarqué. */
public interface ValidateurSchema {

    /** @return les erreurs, vide si le document est conforme */
    List<String> valider(String schema, String json);
}
