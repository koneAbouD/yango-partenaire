package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Duration;

/**
 * Changement de numéro (ADR 0037).
 *
 * @param validite         une demande sans réponse expire après ce délai
 * @param essaisMax        numéros dictés non conformes avant le refus automatique de la demande
 * @param repriseApres     délai après lequel une acceptation interrompue peut être refaite
 * @param demandesParJour  demandes d'un même chauffeur sur 24 h, annulées comprises
 * @param tentativesMax    essais d'un même chauffeur, aboutis ou non, sur la fenêtre des tentatives de connexion : sans
 *                         plafond, il pourrait chercher quels numéros sont inscrits
 */
public record ParametresChangementNumero(Duration validite, int essaisMax, Duration repriseApres,
                                         int demandesParJour, int tentativesMax) {
}
