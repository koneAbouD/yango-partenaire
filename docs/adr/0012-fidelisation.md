# ADR 0012 — Fidélisation : niveaux, moteur de promotions, versements

- Statut : accepté — 12 novembre 2026 (lot 3)

## Niveaux (sections 5.1 et 5.2)
- Classement le 1er du mois (02:00) sur les **courses terminées du mois écoulé** (`activite_journaliere`) : niveau
  le plus élevé dont le seuil est atteint. Un **retard** (échéance du mois passée en `EN_RETARD` ou soldée après
  sa date) fait descendre d'un niveau, jamais sous le premier. Le Platine (« 250 courses et 0 retard ») découle
  de cette règle.
- Le classement est historisé (`historique_niveau`, clé chauffeur + mois) : un mois déjà classé n'est pas
  recalculé, le job est rejouable.
- Si le niveau porte un `work_rule_id`, la règle de travail est appliquée chez Yango par l'outbox
  (`CHANGEMENT_REGLE`). L'API n'offre pas de modification partielle : le client lit le profil
  (`GET /v2/parks/contractors/driver-profile`), change `account.work_rule_id` et renvoie le corps complet
  (`PUT`). Le PUT est idempotent ; s'il n'y a rien à changer, aucun appel d'écriture n'est fait. Sans
  `work_rule_id`, rien n'est envoyé (le parc garde la règle actuelle). Pendant l'offre de bienvenue, la règle
  n'est pas modifiée par le classement.

## Moteur de promotions (section 5.3)
- La règle est un document JSON validé par `schemas/regle-promotion.schema.json` (draft 2020-12) puis par des
  contrôles de cohérence (dates, intervalle, cible non vide). Le budget est en colonnes pour pouvoir être
  consommé atomiquement.
- Évaluation quotidienne (05:00) de la **dernière période terminée** de la récurrence (jour, semaine ISO, mois ;
  une promotion ponctuelle est évaluée une fois après sa fin). Une période évaluée est enregistrée
  (`evaluation_promotion`) et n'est pas réévaluée.
- Ordre : priorité décroissante. Une récompense d'une règle **non cumulable** exclut toute autre promotion sur
  une période qui la chevauche, et une règle non cumulable n'est pas attribuée si une autre promotion couvre déjà
  la période.
- **Budget (scénario 8)** : chaque attribution est une transaction courte qui exécute
  `UPDATE regle_promotion SET budget_consomme = budget_consomme + m WHERE … AND budget_consomme + m <= budget_max`
  avant d'insérer la récompense (contrainte `CHECK` en plus). Deux attributions simultanées ne peuvent pas
  dépasser le budget ; l'ordre d'attribution entre chauffeurs éligibles est l'ordre des identifiants (premier
  arrivé, premier servi), sans répartition proportionnelle.
- Les métriques disponibles sont celles que le parc mesure déjà : courses, heures de connexion, montant
  remboursé, retards, ancienneté, filleuls actifs, taux d'annulation. « Note » n'est pas disponible (non fournie
  par les endpoints utilisés) et n'est pas proposée.

## Récompenses et versements
- Statuts : `EN_ATTENTE` → `VALIDEE` → `VERSEMENT_EN_COURS` → `VERSEE`, ou `REFUSEE` / `ECHEC`.
- Au-dessus de `fidelite.seuil-versement-auto` (5 000 FCFA par défaut) une validation par un gestionnaire est
  exigée ; en dessous, la récompense est validée d'office. Les récompenses en points seuls sont créditées
  immédiatement.
- Versement sur le **solde Yango** par l'outbox : `BONUS` (kind `bonus`), ou `REFERAL` (kind `referal` avec
  parent et filleul) pour le parrainage. Écriture **623-PROMOTIONS / 512-YANGO au succès seulement**. Refus ou
  échec : budget rendu (et points recrédités pour un échange) ; une opération relancée qui réussit ensuite
  est comptabilisée et reprend le budget.

## Points, cashback, parrainage, bienvenue (valeurs d'exemple, `fidelite.*`)
- Points : 1 par course × multiplicateur du niveau, 20 par échéance soldée à l'heure ; références idempotentes
  (`courses-<chauffeur>-<jour>`, `echeance-<id>`). Échange : 500 points = 2 500 FCFA, sans validation, solde
  lu sous verrou de la fiche chauffeur.
- Cashback : 2 % des remboursements du mois, plafonné à 1 000 FCFA, un seul par chauffeur et par mois.
- Parrainage : code = 8 premiers caractères de l'identifiant interne, saisi par un gestionnaire (pas
  d'auto-déclaration par le chauffeur, pour limiter la fraude). Prime de 2 000 FCFA quand le filleul atteint 50
  courses dans ses 30 premiers jours (à partir de la date d'inscription, sinon de création Yango), une fois par
  filleul. `required_orders_count` n'est pas transmis : l'objectif est déjà vérifié par le parc.
- Offre de bienvenue : ouverte quand un profil est créé avec la règle `prospection.work-rule-bienvenue` ; après
  `fidelite.jours-bienvenue` jours, retour sur la règle du niveau, sinon `fidelite.work-rule-standard` ; sans
  règle cible, l'offre est close avec une alerte pour traitement manuel.
