package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.util.List;

import ci.tmk.partenaire.application.domain.yango.CategorieParametree;
import ci.tmk.partenaire.application.domain.yango.CategorieTransactionYango;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.UsageCategorie;
import ci.tmk.partenaire.application.ports.persistence.ReferentielYangoRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ReferentielYangoRepositoryAdapter implements ReferentielYangoRepository {

    private final JdbcClient jdbc;

    ReferentielYangoRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void remplacerReglesTravail(List<RegleTravailYango> regles) {
        // Une règle disparue de Yango est conservée mais désactivée (elle peut être référencée).
        jdbc.sql("UPDATE regle_travail_yango SET actif = false, maj_le = now()").update();
        regles.forEach(r -> jdbc.sql("""
                        INSERT INTO regle_travail_yango (id, nom, actif) VALUES (:id, :nom, :actif)
                        ON CONFLICT (id) DO UPDATE SET nom = EXCLUDED.nom, actif = EXCLUDED.actif, maj_le = now()
                        """)
                .param("id", r.id()).param("nom", r.nom()).param("actif", r.actif()).update());
    }

    @Override
    public void enregistrerCategories(List<CategorieTransactionYango> categories) {
        categories.forEach(c -> jdbc.sql("""
                        INSERT INTO categorie_transaction_yango (id, nom, groupe, actif)
                        VALUES (:id, :nom, :groupe, :actif)
                        ON CONFLICT (id) DO UPDATE
                           SET nom = EXCLUDED.nom, groupe = EXCLUDED.groupe, actif = EXCLUDED.actif, maj_le = now()
                        """)
                .param("id", c.id()).param("nom", c.nom()).param("groupe", c.groupe()).param("actif", c.actif())
                .update());
    }

    @Override
    public List<RegleTravailYango> reglesTravail() {
        return jdbc.sql("SELECT id, nom, actif FROM regle_travail_yango ORDER BY nom")
                .query((rs, i) -> new RegleTravailYango(rs.getString("id"), rs.getString("nom"), rs.getBoolean("actif")))
                .list();
    }

    @Override
    public List<CategorieParametree> categories() {
        return jdbc.sql("SELECT id, nom, groupe, actif, usage FROM categorie_transaction_yango ORDER BY groupe, nom")
                .query((rs, i) -> new CategorieParametree(rs.getString("id"), rs.getString("nom"),
                        rs.getString("groupe"), rs.getBoolean("actif"), UsageCategorie.valueOf(rs.getString("usage"))))
                .list();
    }

    @Override
    public boolean definirUsage(String categorieId, UsageCategorie usage) {
        return jdbc.sql("UPDATE categorie_transaction_yango SET usage = :usage, maj_le = now() WHERE id = :id")
                .param("usage", usage.name()).param("id", categorieId).update() > 0;
    }
}
