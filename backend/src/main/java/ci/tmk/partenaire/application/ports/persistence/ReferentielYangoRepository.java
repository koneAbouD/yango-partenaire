package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;

import ci.tmk.partenaire.application.domain.yango.CategorieParametree;
import ci.tmk.partenaire.application.domain.yango.CategorieTransactionYango;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.UsageCategorie;

/** Copies locales des règles de travail et des catégories de transactions. */
public interface ReferentielYangoRepository {

    /** Remplace les règles : celles absentes de la liste restent mais sont désactivées. */
    void remplacerReglesTravail(List<RegleTravailYango> regles);

    /** Upsert sans toucher à l'usage paramétré. */
    void enregistrerCategories(List<CategorieTransactionYango> categories);

    List<RegleTravailYango> reglesTravail();

    List<CategorieParametree> categories();

    /** @return {@code false} si la catégorie n'existe pas */
    boolean definirUsage(String categorieId, UsageCategorie usage);
}
