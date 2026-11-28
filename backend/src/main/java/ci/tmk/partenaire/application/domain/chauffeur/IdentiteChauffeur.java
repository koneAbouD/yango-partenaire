package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.LocalDate;

/**
 * Identité connue d'un chauffeur, avant ou après une modification (ADR 0026). Pour un chauffeur importé de Yango
 * sans dossier, le permis et les dates ne sont pas connus localement : ces champs sont {@code null}.
 */
public record IdentiteChauffeur(String prenom, String nom, String telephone, String numeroPermis, String permisPays,
                                LocalDate permisDelivreLe, LocalDate permisExpireLe, LocalDate dateNaissance,
                                LocalDate conduitDepuis) {

    public IdentiteChauffeur avec(ModificationChauffeur m) {
        return new IdentiteChauffeur(ou(m.prenom(), prenom), ou(m.nom(), nom), ou(m.telephone(), telephone),
                ou(m.numeroPermis(), numeroPermis), ou(m.permisPays(), permisPays),
                ou(m.permisDelivreLe(), permisDelivreLe), ou(m.permisExpireLe(), permisExpireLe),
                ou(m.dateNaissance(), dateNaissance), ou(m.conduitDepuis(), conduitDepuis));
    }

    private static <T> T ou(T nouveau, T actuel) {
        return nouveau == null ? actuel : nouveau;
    }
}
