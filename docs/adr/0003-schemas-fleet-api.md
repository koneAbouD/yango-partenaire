# ADR 0003 — Schémas de la Fleet API et hypothèses à valider

- Statut : accepté — 9 novembre 2026 (lot 0)

## Contexte
La Fleet API Yango reprend celle de Yandex Fleet. Les schémas des transactions v3, du statut et du solde
bloqué ont été repris de la documentation publique Yandex Fleet (même chemins, même format de montant
`^-?[0-9]+(\.[0-9]{1,4})?$`). Quelques points ne sont pas documentés ou pas vérifiables sans clé.

## Décisions
- **Transactions v3** : `amount` en chaîne entière, `condition.balance_min` pour les retenues, `data.kind` parmi
  `topup` (avec `fee_amount: "0"`, obligatoire), `bonus`, `referal`, `other` (avec `reason`, obligatoire).
- **Statut** : `GET /v3/parks/driver-profiles/transactions/status?park_id&contractor_profile_id&id&version`,
  statut lu dans `version_info.status`.
- **Profils** : filtre incrémental `query.park.updated_at.from`, tri `driver_profile.created_date`, projection
  `fields` limitée (section 11). La vraie API (29/11/2026) refuse `updated_at` dans `fields.driver_profile`
  (« not parseable into DriverProfileField ») : il n'est ni projeté ni utilisé pour le tri ; `maj_yango` reste
  vide tant que la réponse ne le porte pas. Le filtre `query.park.updated_at` reste à confirmer au premier
  passage incrémental.
- **Curseurs** (`orders/list`, `transactions/list`) : omis à la première page ; une chaîne vide est refusée
  (longueur minimale 1).
- **Dates** : ISO 8601 accepté avec ou sans « : » dans le décalage (`+0000`).
- **HTTP/1.1** forcé (le client JDK tente sinon un upgrade h2c, mal supporté par certains proxys).
- **Redirections** jamais suivies : un 308 lève `URL_DEPLACEE` et est journalisé en erreur.
- **Retry** : 429, 5xx et pannes réseau, avec backoff exponentiel + jitter. Les écritures portent toujours un
  jeton d'idempotence ; les `POST …/list` sont des lectures sans effet de bord et sont aussi rejouées.
- **Disjoncteur** : seules les pannes (réseau, 429, 5xx) comptent, pas les refus métier (400, 403, 409).

## Points à trancher avant le lot 1 (section 12)
Test réel d'une recharge de 100 FCFA puis d'une retenue de 100 FCFA avec la clé du parc : droit d'écriture
(sinon 403 → mode `MANUEL`), débit du solde du parc, frais, catégories de transaction concernées.
