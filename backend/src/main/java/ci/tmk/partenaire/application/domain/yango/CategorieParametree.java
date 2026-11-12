package ci.tmk.partenaire.application.domain.yango;

/** Catégorie de transaction Yango et son usage dans les calculs (paramétré par l'administrateur). */
public record CategorieParametree(String id, String nom, String groupe, boolean actif, UsageCategorie usage) {
}
