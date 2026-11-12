package ci.tmk.partenaire.application.domain.chauffeur;

/** Critères facultatifs de recherche ({@code null} = pas de filtre). */
public record FiltreChauffeurs(StatutChauffeur statut, String niveau, String workStatus, String texte,
                               int limite, int offset) {
}
