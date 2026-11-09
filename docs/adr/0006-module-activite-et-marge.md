# ADR 0006 — Module `activite` et calcul de la marge partenaire

- Statut : accepté — 9 novembre 2026 (lot 1)

## Contexte
La section 7 fait d'`activite_journaliere` la source unique des modules fidélité, promotion et prospection,
sans lui attribuer de module. Les commandes et transactions brutes de Yango doivent être synchronisées
(fenêtre glissante de 3 h toutes les 15 min, rattrapage de la veille chaque nuit).

## Décisions
- Module `activite` : tables `course_yango`, `transaction_yango` (upsert, rejouables) et `activite_journaliere`.
  Les données brutes gardent le `yango_driver_id` ; l'agrégat est rattaché au chauffeur interne.
- Le recalcul d'une journée se fait en SQL avec jointure sur `chauffeur` et `categorie_transaction_yango`
  (couplage de schéma assumé, en lecture seule, pour éviter de recharger des milliers de lignes en Java).
- Une journée est définie en heure d'Abidjan sur `ended_at` (courses terminées) ou `event_at` (transactions).
- **Marge partenaire = − somme des transactions des catégories `COMMISSION_PARC`** : la commission du parc
  est un débit sur le compte du chauffeur. **À vérifier** sur les premières données réelles (signe, catégories).
- Filtres Yango : `query.park.order.ended_at` pour les commandes, `query.park.transaction.event_at` pour les
  transactions ; pagination par curseur (fin = curseur vide ou page incomplète). À valider sur la vraie API.
- `heures_connexion` reste à 0 jusqu'au lot 4 (`supply-hours`).
