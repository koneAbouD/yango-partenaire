# ADR 0004 — Outbox Yango : statuts, relances et alertes

- Statut : accepté — 9 novembre 2026 (lot 0)

## Contexte
Les écritures Yango sont asynchrones (`in_progress` → `success`/`fail`) et ne doivent jamais être faites dans
une transaction SQL ouverte (section 7).

## Décisions
- Un module métier appelle `OperationYangoService.planifierEcriture` dans **sa** transaction. Le jeton est
  déterministe (`avance-<uuid sans tirets>`) : planifier deux fois la même opération ne crée rien de plus.
- Le job d'envoi (toutes les 5 s) appelle Yango hors transaction, puis enregistre le résultat et publie
  `OperationYangoTerminee` dans une transaction courte (registre d'événements Spring Modulith).
- **Erreur transitoire** à l'envoi : l'opération reste `A_ENVOYER`, renvoyée plus tard avec **le même jeton**
  (backoff `10 s, 30 s, 2 min, 5 min, 15 min`), alerte après 5 tentatives.
- **Refus définitif** (400, 403, 409, 308) : `ECHEC`, alerte. Un 403 indique de basculer en mode `MANUEL`.
- **Polling** : 5 s, 15 s, 1 min, 5 min puis toutes les 5 min avec une alerte unique. Un statut illisible ne
  conclut **jamais** à un échec (l'argent a pu bouger).
- **Relance administrative** d'une opération `ECHEC` : nouveau jeton (`…-r1`, `…-r2`), car Yango renverrait
  sinon la transaction refusée.
- **Mode MANUEL** : l'opération passe `SAISIE_MANUELLE` ; le gestionnaire la fait dans le Control room puis la
  confirme avec sa référence (ou l'abandonne avec un motif).
