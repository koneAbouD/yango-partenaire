package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;

/**
 * @param workRuleBienvenue règle de travail « bienvenue » affectée à la création du profil (vide = celle par défaut du parc)
 * @param limiteSolde       {@code balance_limit} du compte Yango créé
 * @param rafaleParHeure    au-delà, l'inscription est signalée comme suspecte
 * @param dossiersMemePosition au-delà, plusieurs dossiers au même endroit sont signalés
 * @param ecartPositionDegres  rayon (en degrés, ≈ 30 m pour 0,0003) considéré comme « même position »
 * @param tauxActivationAlerte un taux d'activation inférieur déclenche une alerte au calcul mensuel
 */
public record ParametresProspection(String workRuleBienvenue, String limiteSolde, int rafaleParHeure,
                                    int dossiersMemePosition, BigDecimal ecartPositionDegres,
                                    BigDecimal tauxActivationAlerte, int tailleMaxDocumentOctets) {
}
