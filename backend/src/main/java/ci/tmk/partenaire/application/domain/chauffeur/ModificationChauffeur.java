package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Modification de l'identité d'un chauffeur (ADR 0026) : un champ {@code null} reste inchangé. Arrivée au cas
 * d'usage, la saisie est normalisée (téléphone {@code +225…}, permis en lettres et chiffres majuscules, pays en
 * minuscules) ; c'est sous cette forme qu'elle part chez Yango.
 */
public record ModificationChauffeur(String prenom, String nom, String telephone, String numeroPermis,
                                    String permisPays, LocalDate permisDelivreLe, LocalDate permisExpireLe,
                                    LocalDate dateNaissance, LocalDate conduitDepuis) {

    public boolean vide() {
        return champs().isEmpty();
    }

    /** Noms des champs renseignés, pour l'audit (jamais leurs valeurs : téléphone et permis restent protégés). */
    public List<String> champs() {
        List<String> champs = new ArrayList<>();
        ajouter(champs, "prenom", prenom);
        ajouter(champs, "nom", nom);
        ajouter(champs, "telephone", telephone);
        ajouter(champs, "numeroPermis", numeroPermis);
        ajouter(champs, "permisPays", permisPays);
        ajouter(champs, "permisDelivreLe", permisDelivreLe);
        ajouter(champs, "permisExpireLe", permisExpireLe);
        ajouter(champs, "dateNaissance", dateNaissance);
        ajouter(champs, "conduitDepuis", conduitDepuis);
        return champs;
    }

    /** Seulement ce qui change par rapport à {@code actuelle} : une valeur identique n'est pas renvoyée à Yango. */
    public ModificationChauffeur differenceAvec(IdentiteChauffeur actuelle) {
        return new ModificationChauffeur(change(prenom, actuelle.prenom()), change(nom, actuelle.nom()),
                change(telephone, actuelle.telephone()), change(numeroPermis, actuelle.numeroPermis()),
                change(permisPays, actuelle.permisPays()), change(permisDelivreLe, actuelle.permisDelivreLe()),
                change(permisExpireLe, actuelle.permisExpireLe()), change(dateNaissance, actuelle.dateNaissance()),
                change(conduitDepuis, actuelle.conduitDepuis()));
    }

    private static <T> T change(T saisi, T actuel) {
        return saisi == null || Objects.equals(saisi, actuel) ? null : saisi;
    }

    private static void ajouter(List<String> champs, String nom, Object valeur) {
        if (valeur != null) {
            champs.add(nom);
        }
    }
}
