package ci.tmk.partenaire.application.domain.fidelite;

import java.math.BigDecimal;
import java.util.UUID;

/** Mesures d'un chauffeur sur une période ; le taux d'annulation est en pourcentage. */
public record MetriquesChauffeur(UUID chauffeurId, String yangoDriverId, String niveau, int coursesTerminees, BigDecimal heuresConnexion,
                                 long montantRembourse, int retards, int ancienneteJours, int filleulsActifs,
                                 BigDecimal tauxAnnulation) {

    public BigDecimal valeur(Metrique metrique) {
        return switch (metrique) {
            case COURSES_TERMINEES -> BigDecimal.valueOf(coursesTerminees);
            case HEURES_CONNEXION -> heuresConnexion;
            case MONTANT_REMBOURSE -> BigDecimal.valueOf(montantRembourse);
            case RETARDS -> BigDecimal.valueOf(retards);
            case ANCIENNETE_JOURS -> BigDecimal.valueOf(ancienneteJours);
            case FILLEULS_ACTIFS -> BigDecimal.valueOf(filleulsActifs);
            case TAUX_ANNULATION -> tauxAnnulation;
        };
    }
}
