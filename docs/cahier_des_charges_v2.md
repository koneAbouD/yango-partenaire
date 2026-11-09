# Cahier des charges — Application Partenaire Yango (v2, optimisée Fleet API)

Version 2 · 9 novembre 2026 · @Abou
Document destiné à être exécuté par Claude Code. Les sections 0, 13 et 14 sont des consignes de développement.

---

## 0. Ce qui change par rapport à la v1 (synthèse)

| # | Optimisation | Impact |
| --- | --- | --- |
| 1 | La **recharge du solde chauffeur se fait par l'API** (`POST /v3/parks/driver-profiles/transactions`, `kind: topup`) au lieu d'une saisie manuelle dans Yango | Plus de double saisie, référence Yango attachée à chaque dette |
| 2 | La **retenue sur gains est faisable** : transaction v3 à montant négatif, protégée par `condition.balance_min` | Devient le canal de remboursement principal (si la convention le prévoit) |
| 3 | Les **primes chauffeurs (bonus, parrainage, cashback) sont versées sur le solde Yango** (`kind: bonus`, `kind: referal`) | Pas de cash à manipuler, traçabilité côté Yango |
| 4 | Les **avantages « réduction de commission partenaire »** (Platine, offre de bienvenue) passent par un **changement de règle de travail** (`work_rule_id`) | Avantage réellement appliqué par Yango, sans calcul manuel |
| 5 | Les **prospecteurs créent le profil chauffeur directement dans Yango** (`POST /v2/parks/contractors/driver-profile`) | `yango_driver_id` connu dès l'inscription, activation mesurable automatiquement |
| 6 | Les statistiques d'activité viennent de `orders/list`, `transactions/list` et `supply-hours` | Source unique fiable pour fidélité, promotions et prospection |
| 7 | L'**intégration Yango passe du lot 4 au lot 0/1** | Tout le reste en dépend (activation, niveaux, marge) |
| 8 | Ajout d'un **état intermédiaire `RECHARGE_EN_COURS`** : les transactions Yango sont asynchrones (`in_progress` → `success`/`fail`) | Pas de dette créée pour une recharge échouée |
| 9 | Vue matérialisée remplacée par une **table de projection `solde_chauffeur`** mise à jour dans la même transaction que le journal | Évite les `REFRESH` coûteux et bloquants |
| 10 | Verrou par chauffeur lors du calcul du crédit disponible | Empêche deux avances simultanées au-delà du plafond |
| 11 | Incohérences corrigées : coefficient qualité (trou 0–10 %), seuil de contentieux (J+15 vs 30 j), choix Riverpod/Bloc tranché, OTP Keycloak précisé | Spécification sans ambiguïté pour le développement |
| 12 | Ajout de critères d'acceptation, d'une stratégie de test (WireMock pour Yango) et de conventions de code | Claude Code peut livrer et vérifier chaque lot de façon autonome |

---

## 1. Contexte, objectifs et périmètre

En tant que partenaire de flotte Yango en Côte d'Ivoire, le partenaire avance régulièrement des rechargements de solde aux chauffeurs pour qu'ils puissent continuer à recevoir des courses. Ces avances sont aujourd'hui suivies à la main (cahier, Excel, WhatsApp), ce qui entraîne des oublis de remboursement, des litiges et aucune visibilité sur le risque.

**Objectifs**

- Suivre chaque avance de rechargement comme une dette traçable : plafond, échéance, remboursements partiels, relances, **recharge et retenue automatisées via la Fleet API**.
- Fidéliser les chauffeurs avec des modèles de promotion configurables (niveaux, bonus d'objectifs, points, cashback, parrainage), **versés directement sur leur solde Yango**.
- Piloter et rémunérer les prospecteurs sur la base de chauffeurs **réellement actifs**, mesurés par les courses terminées remontées par l'API.
- Donner au partenaire un tableau de bord : encours, taux de recouvrement, chauffeurs actifs, coût d'acquisition, marge réelle.

**Hors périmètre (V1)** : comptabilité générale, paie des salariés, gestion des véhicules au-delà des informations de base (lecture seule depuis Yango).

**Conventions**

- Devise : franc CFA (XOF), montants stockés en `BIGINT` (pas de centimes).
- Fuseau horaire métier : `Africa/Abidjan` (UTC+0). Toutes les dates stockées en `timestamptz`.
- Un seul parc Yango en V1, mais `park_id` est une configuration (pas une constante) pour permettre le multi-parc plus tard.

## 2. Acteurs et rôles

| Rôle | Description | Accès |
| --- | --- | --- |
| Administrateur (partenaire) | Propriétaire du compte, définit les règles de crédit, promotions et rémunérations | Back-office complet |
| Gestionnaire / caissier | Octroie les avances, encaisse les remboursements, suit les retards, valide les dossiers | Back-office + app mobile |
| Chauffeur | Demande une recharge, rembourse, consulte sa dette, ses points et promotions | App mobile (espace chauffeur) |
| Prospecteur | Inscrit de nouveaux chauffeurs, suit ses commissions et paiements | App mobile (espace prospecteur) |
| Superviseur prospection (optionnel) | Encadre une équipe de prospecteurs, valide les dossiers | App mobile + back-office restreint |
| Système (jobs) | Synchronisation Yango, relances, retenues, calculs | Compte technique |

Une seule application Flutter avec des espaces selon le rôle, plus un back-office Flutter Web.

## 3. Intégration Yango Fleet API (nouvelle section, socle de tout le reste)

### 3.1 Accès

- Base URL : `https://fleet-api.yango.tech`, HTTPS, JSON.
- Authentification par en-têtes : `X-Client-ID`, `X-API-Key` ; `park_id` dans le corps ou la query (certaines routes utilisent l'en-tête `X-Park-ID`, ex. `blocked-balance`).
- Les identifiants s'obtiennent dans le Control room → Paramètres → API, **uniquement avec le rôle « Directeur »**.
- En-tête `Accept-Language: fr` pour les libellés.
- Secrets jamais en base ni dans le dépôt : variables d'environnement injectées par Docker (fichier `.env` hors Git, ou Docker secrets).
- Codes à gérer : 400, 401, 403 (droits insuffisants, typiquement clé sans droit « transactions »), 404, 409 (conflit), 429 (limite atteinte), 500, et 308 (URL déplacée → alerter, ne pas suivre aveuglément pour un POST).

### 3.2 Endpoints utilisés et usage dans l'application

| Endpoint | Usage dans l'app | Fréquence |
| --- | --- | --- |
| `POST /v1/parks/driver-profiles/list` | Synchronisation des chauffeurs : identité, téléphones, permis, `work_status` (`working`, `not_working`, `fired`), `current_status` (`offline`, `free`, `busy`, `in_order_*`), `work_rule_id`, compte (`balance`, `balance_limit`), date de création. Pagination `limit`/`offset`, tri possible sur `updated_at` | Toutes les 15 min (incrémental par `updated_at`), complet chaque nuit |
| `GET /v2/parks/contractors/driver-profile` | Détail d'un chauffeur (fiche, contrôle à la validation d'un dossier) | À la demande |
| `POST /v2/parks/contractors/driver-profile` | Création du profil par le prospecteur après validation du dossier (supporte un jeton d'idempotence) | À la demande |
| `PUT /v2/parks/contractors/driver-profile` | Changement de règle de travail (avantage de niveau, offre de bienvenue), mise à jour des infos | À la demande / recalcul mensuel des niveaux |
| `GET /v1/parks/driver-work-rules` | Liste des règles de travail (commissions partenaire) pour le paramétrage des niveaux | Chaque nuit + bouton « rafraîchir » |
| `POST /v1/parks/orders/list` | Courses : statut (`complete`, `cancelled`, `failed`…), `booked_at`, `ended_at`, prix, mode de paiement, catégorie, chauffeur. Filtres par intervalle de dates et statuts, **max 50 par page**, pagination par curseur | Toutes les 15 min, fenêtre glissante de 3 h (upsert par `order_id`) + rattrapage de la veille chaque nuit |
| `POST /v2/parks/transactions/list` | Toutes les transactions du parc (montant, catégorie, chauffeur, commande, description). **Max 1 000 par page**, curseur | Toutes les 15 min (fenêtre glissante) + rattrapage nocturne |
| `POST /v2/parks/driver-profiles/transactions/list` | Historique de transactions d'un chauffeur (fiche chauffeur, litiges) | À la demande |
| `POST /v2/parks/transactions/categories/list` | Catégories de transactions (pour identifier la commission partenaire, les recharges, les bonus) | Chaque nuit |
| `GET /v1/parks/contractors/blocked-balance` | Solde et solde bloqué (bonus, sans espèces, pourboires…) : base du calcul de la retenue | Avant chaque retenue |
| `GET /v2/parks/contractors/supply-hours` | Temps de connexion sur une période (critère de fidélité, détection de chauffeurs inactifs) | Chaque nuit, uniquement pour les chauffeurs concernés |
| `POST /v3/parks/driver-profiles/transactions` | **Écriture sur le solde chauffeur** : recharge (`topup`), retenue (montant négatif, `other`), bonus (`bonus`), parrainage (`referal`). En-tête `X-Idempotency-Token` (16–64 caractères ASCII) | À chaque opération |
| `GET /v3/parks/driver-profiles/transactions/status` | Statut asynchrone d'une transaction (`in_progress`, `success`, `fail`) | Polling après chaque écriture |

Non utilisés en V1 : `vehicles/car` (lecture seule via la liste des profils), `car-bindings`, profils coursiers, `orders/track`, et `POST /v2/parks/driver-profiles/transactions` (**obsolète**, ne pas utiliser).

### 3.3 Règles d'écriture sur le solde Yango (transactions v3)

- Montant au format chaîne `^-?[0-9]+(\.[0-9]{1,4})?$` : convertir le `BIGINT` XOF en chaîne entière (`5000` → `"5000"`). En lecture, refuser silencieusement aucune valeur : si une partie décimale non nulle arrive, arrondir et journaliser un avertissement.
- **Idempotence** : jeton déterministe dérivé de l'opération interne (ex. `avance-<uuid sans tirets>`), stocké dans `operation_yango`. Une relance réseau réutilise le même jeton.
- **Asynchrone** : la réponse renvoie un `id`, une `version` et un statut. Tant que le statut est `in_progress`, un job interroge `/transactions/status` (backoff : 5 s, 15 s, 1 min, 5 min, puis alerte). L'écriture comptable interne n'est passée **qu'au statut `success`**.
- **Correction** : ne pas réécrire une transaction (champ `version`) ; passer une transaction inverse, comme dans le journal interne.
- **Retenue sûre** : toute retenue utilise `condition.balance_min` = montant retenu + solde plancher configuré, pour ne jamais faire passer le chauffeur sous le seuil qui l'empêcherait de travailler.
- Prérequis à vérifier au démarrage du lot 1 : la clé API doit avoir le droit d'écrire des transactions (sinon 403). Si ce droit n'est pas disponible, l'application bascule en mode « saisie manuelle » : le gestionnaire fait la recharge dans le Control room et saisit la référence (fonctionnalité conservée comme repli).

### 3.4 Robustesse du client

- Client HTTP dédié (module `yango`), timeouts (connexion 5 s, lecture 20 s), retry avec backoff exponentiel et jitter sur 429/5xx, **jamais de retry automatique sur un POST sans jeton d'idempotence**.
- Limiteur de débit côté client (Resilience4j `RateLimiter`, valeur configurable, par défaut 5 requêtes/s) car la doc ne publie pas de quota.
- Disjoncteur (Resilience4j `CircuitBreaker`) : si l'API est indisponible, l'app continue en mode dégradé (demandes mises en file, recharges validées mais en attente).
- Table `sync_etat` : dernier curseur, dernière fenêtre synchronisée, dernier succès, par flux (chauffeurs, commandes, transactions). Les synchronisations sont **rejouables** (upsert) et protégées par ShedLock.
- Aucun webhook n'existe côté Yango : tout repose sur du polling planifié.
- Repli CSV : import des exports du Control room si l'API est indisponible (même format cible que la synchronisation).

### 3.5 Données dérivées

- `activite_journaliere` est calculée à partir des commandes `complete` (date = `ended_at` en heure d'Abidjan) et des transactions du parc.
- **Marge partenaire** = somme des transactions de la (ou des) catégorie(s) « commission partenaire », identifiées une fois dans le paramétrage via `categories/list` (table `categorie_transaction_yango`, colonne `usage`).
- Un chauffeur passé en `work_status = fired` déclenche l'examen de ses dettes (passage en contentieux proposé).

## 4. Module 1 : gestion des dettes de rechargement

### 4.1 Principe

1. Le chauffeur demande une recharge (app), ou le gestionnaire la saisit pour lui.
2. Le système calcule le crédit disponible **sous verrou par chauffeur** (`SELECT … FOR UPDATE` sur la ligne `solde_chauffeur`) : plafond − encours − demandes en attente.
3. Validation : automatique sous un seuil et selon le niveau, sinon par le gestionnaire (double validation au-dessus d'un second seuil).
4. Le système envoie une transaction `topup` à Yango (statut `RECHARGE_EN_COURS`).
5. Au statut `success`, la dette est créée avec son échéance (statut `EN_COURS`) et l'écriture comptable est passée. Au statut `fail`, la demande passe en `ECHEC_RECHARGE`, le gestionnaire est alerté.
6. Le chauffeur rembourse en une ou plusieurs fois : **retenue automatique sur le solde Yango**, espèces, Wave, Orange Money, MTN MoMo, Moov Money.

### 4.2 Règles de gestion

- **Plafond de crédit** défini par le niveau de fidélité (Bronze 10 000, Argent 20 000, Or 35 000, Platine 50 000 FCFA), modifiable individuellement par l'administrateur.
- **Délai de remboursement** paramétrable par niveau, avec échéancier possible (ex. 2 ou 3 versements).
- **Imputation FIFO** : un remboursement solde d'abord l'échéance la plus ancienne.
- **Blocage automatique** de toute nouvelle avance si l'encours atteint le plafond, si une échéance est en retard de plus de N jours (paramètre, défaut 3), ou si le chauffeur est `fired` / `not_working` depuis plus de N jours.
- **Retenue automatique sur gains** (si la convention signée l'autorise, champ `retenue_autorisee`) :
  - job toutes les heures entre 6 h et 23 h (paramétrable) pour les chauffeurs ayant une échéance due ;
  - montant = min(montant dû, solde − solde bloqué − solde plancher) ; rien si le résultat est inférieur au minimum de retenue (défaut 500 FCFA) ;
  - transaction v3 négative avec `condition.balance_min` ; au succès, création d'un `remboursement` de canal `RETENUE_YANGO` puis imputation FIFO ;
  - notification push au chauffeur à chaque retenue.
- **Frais de service / pénalités** : désactivés par défaut, activables seulement si prévus dans la convention (voir section 11).
- **Remise de dette / annulation** : administrateur uniquement, motif obligatoire, double validation, écriture inverse dans le journal.

### 4.3 Cycle de vie

`DEMANDEE → VALIDEE → RECHARGE_EN_COURS → EN_COURS → PARTIELLEMENT_REMBOURSEE → SOLDEE`

Branches : `REFUSEE`, `ECHEC_RECHARGE`, `EN_RETARD` (échéance dépassée), `CONTENTIEUX`, `ANNULEE` (remise de dette).

Passage en `CONTENTIEUX` : **proposé** à l'administrateur à J+15, **automatique** à J+30 ou dès que le chauffeur est `fired` avec une dette ouverte.

Machine à états implémentée explicitement (enum + table des transitions autorisées), toute transition interdite lève une exception métier.

### 4.4 Relances automatiques

| Moment | Canal | Message |
| --- | --- | --- |
| J-1 avant échéance | Push + SMS | Rappel du montant ; indique si la retenue automatique est active |
| Jour J | Push + WhatsApp | Rappel + lien de paiement mobile money |
| J+3 | SMS + alerte gestionnaire | Retard, nouvelles avances bloquées |
| J+15 | Alerte administrateur | Passage en contentieux proposé |
| J+30 | Alerte administrateur | Passage automatique en contentieux |

Pour un délai de 48 h, la relance J-1 est envoyée 24 h avant l'échéance. Gabarits de messages en français, paramétrables depuis le back-office.

### 4.5 Journal comptable

Chaque mouvement est une écriture **immuable** en partie double (table en insertion seule, `UPDATE`/`DELETE` interdits par trigger). Une correction se fait par une écriture inverse.

Plan de comptes minimal :

| Compte | Nature |
| --- | --- |
| `411-<chauffeur>` | Créance sur le chauffeur |
| `512-YANGO` | Solde du parc chez Yango (sorties de recharges, entrées de retenues) |
| `531-CAISSE-<gestionnaire>` | Espèces encaissées par gestionnaire |
| `512-MM-<opérateur>` | Mobile money (Wave, Orange, MTN, Moov) |
| `706-FRAIS` | Frais de service (si activés) |
| `654-REMISES` | Remises et pertes sur créances |
| `623-PROMOTIONS` | Coût des primes et bonus chauffeurs |
| `622-PROSPECTION` | Commissions prospecteurs |

La table `solde_chauffeur` (projection) est mise à jour **dans la même transaction SQL** que les écritures ; un job nocturne vérifie qu'elle est égale à la somme du journal et alerte en cas d'écart.

### 4.6 Indicateurs

Encours total, encours en retard (par tranche 1–3, 4–15, 16–30, > 30 jours), taux de recouvrement à 7 et 30 jours, part recouvrée par retenue automatique, délai moyen de remboursement, top 10 des débiteurs, encours par gestionnaire, recharges en échec.

## 5. Module 2 : promotions et fidélisation

### 5.1 Modèles proposés

| Modèle | Fonctionnement | Exemple de paramétrage | Versement |
| --- | --- | --- | --- |
| Niveaux de fidélité | Classement mensuel selon courses terminées, heures de connexion et ponctualité de remboursement | Bronze < 80 courses/mois ; Argent 80–149 ; Or 150–249 ; Platine ≥ 250 et 0 retard | Avantages (section 5.2) |
| Bonus d'objectif | Prime si un palier de courses est atteint | 60 courses/semaine → 2 000 ; 90 → 4 000 ; 120 → 7 000 FCFA | Transaction `bonus` sur le solde Yango |
| Points de fidélité | Points par course et par remboursement à temps, échangeables | 1 point/course, 20 points/remboursement à l'heure ; 500 points = 2 500 FCFA | Échange en transaction `bonus` ou en recharge offerte |
| Cashback remboursement | Ristourne si la dette est soldée avant l'échéance | 2 % du montant remboursé en avance, plafonné à 1 000 FCFA/mois | Transaction `bonus` |
| Parrainage chauffeur | Prime au parrain quand le filleul devient actif | 2 000 FCFA après 50 courses du filleul en 30 jours | Transaction `referal` (parent/enfant, nombre de commandes requis) |
| Offre de bienvenue | Conditions avantageuses le 1er mois | Règle de travail à commission réduite pendant 30 jours, première recharge sans frais | Changement de `work_rule_id` puis retour automatique |
| Promotions ponctuelles | Campagne limitée dans le temps | Heures de pointe, fêtes, week-end, zone | Transaction `bonus` |

Les montants sont des exemples à calibrer selon la marge réelle par chauffeur (désormais calculée automatiquement, section 3.5).

### 5.2 Avantages par niveau

| Niveau | Plafond de crédit | Délai | Multiplicateur de points | Règle de travail Yango | Autres avantages |
| --- | --- | --- | --- | --- | --- |
| Bronze | 10 000 FCFA | 48 h | x1 | Standard | — |
| Argent | 20 000 FCFA | 3 jours | x1,2 | Standard | Validation automatique des recharges |
| Or | 35 000 FCFA | 5 jours | x1,5 | Standard | Remboursement en 2 fois |
| Platine | 50 000 FCFA | 7 jours | x2 | Commission réduite | Priorité sur les promotions |

La correspondance niveau → `work_rule_id` est paramétrée dans le back-office à partir de la liste renvoyée par `driver-work-rules`. Le recalcul mensuel (le 1er à 02:00) met à jour le niveau et, si besoin, la règle de travail via `PUT driver-profile`.

Un chauffeur ayant eu un retard dans le mois rétrograde d'un niveau au recalcul suivant (jamais en dessous de Bronze).

### 5.3 Moteur de règles

Chaque promotion est un objet configurable depuis le back-office, sans développement :

- **Cible** : tous, un niveau, une liste, les nouveaux chauffeurs, une zone.
- **Période** : début, fin, récurrence (quotidienne, hebdomadaire, mensuelle).
- **Conditions** : métriques `COURSES_TERMINEES`, `HEURES_CONNEXION`, `MONTANT_REMBOURSE`, `RETARDS`, `ANCIENNETE_JOURS`, `FILLEULS_ACTIFS`, `TAUX_ANNULATION`, avec opérateurs `>=`, `<=`, `=`, `entre`.
- **Récompense** : montant fixe, pourcentage, points, recharge offerte, changement de plafond.
- **Garde-fous** : budget total, plafond par chauffeur, cumul (cumulable ou exclusive), priorité.

```json
{
  "code": "OBJ_SEMAINE_90",
  "type": "BONUS_OBJECTIF",
  "cible": {"niveaux": ["ARGENT", "OR", "PLATINE"]},
  "periode": {"recurrence": "HEBDOMADAIRE"},
  "conditions": [{"metrique": "COURSES_TERMINEES", "operateur": ">=", "valeur": 90}],
  "recompense": {"type": "MONTANT", "valeur": 4000, "versement": "YANGO_BONUS"},
  "budget_max": 500000,
  "plafond_par_chauffeur": 4000,
  "cumulable": false,
  "priorite": 10
}
```

Le JSON est validé par un JSON Schema côté backend (rejet à l'enregistrement si invalide). Un job quotidien et hebdomadaire évalue les règles sur `activite_journaliere`, crée les récompenses `EN_ATTENTE`, puis le gestionnaire les valide (ou versement automatique sous un seuil). Le versement crée une transaction Yango `bonus` ; la récompense passe `VERSEE` au statut `success`. Le budget consommé est décrémenté de façon atomique.

## 6. Module 3 : rémunération des prospecteurs

### 6.1 Principes

- On paie des **chauffeurs actifs**, mesurés par les courses `complete` remontées par l'API, pas des inscriptions.
- Rémunération étalée pour récompenser la qualité (chauffeurs qui restent et qui remboursent).
- Le coût d'acquisition doit rester inférieur à la marge réelle des 3 premiers mois (calculée, section 3.5).

### 6.2 Parcours d'inscription

1. Le prospecteur saisit le dossier dans l'app (hors ligne possible) : identité, téléphone, permis, photos géolocalisées et horodatées.
2. Contrôle de doublon local (empreintes) et contre les profils du parc synchronisés (téléphone, numéro de permis normalisé).
3. Validation par un gestionnaire ou superviseur.
4. Création du profil dans Yango via `POST /v2/parks/contractors/driver-profile` (jeton d'idempotence = id de l'inscription), affectation de la règle de travail « bienvenue ».
5. Le `yango_driver_id` renvoyé est enregistré : le compteur d'activation démarre.

Si le profil existe déjà ailleurs chez Yango, l'API ne permet pas de le savoir par avance : l'erreur renvoyée à la création est stockée et le dossier passe en `REJETE_DOUBLON` (pas de prime).

### 6.3 Composantes

| Composante | Déclencheur | Montant (exemple) |
| --- | --- | --- |
| Prime d'activation | Profil créé + 10 courses terminées dans les 14 jours | 2 000 FCFA |
| Prime de rétention | 60 courses terminées dans les 30 premiers jours | 3 000 FCFA |
| Commission récurrente | Pendant 3 mois, sur la marge partenaire réelle de chaque chauffeur apporté | 10 % de la marge |
| Bonus de palier mensuel | Chauffeurs activés dans le mois | 1–10 : base ; 11–25 : +20 % sur les primes ; ≥ 26 : +40 % |
| Fixe (optionnel) | Prospecteur salarié uniquement | À définir ; indépendant 100 % variable |

### 6.4 Coefficient qualité et retenues

- Coefficient appliqué à la commission récurrente selon la part des chauffeurs apportés ayant une dette en retard : **< 10 % → 1,0 ; 10 à 20 % → 0,8 ; > 20 % → 0,5**.
- **Reprise (clawback)** : chauffeur frauduleux (faux documents, doublon détecté après coup) → primes déduites du paiement suivant (ligne de commission négative).
- Pas de prime pour un chauffeur déjà présent dans le parc dans les 90 derniers jours, sauf règle de réactivation.

### 6.5 Exemple de calcul mensuel

Hypothèse : marge partenaire moyenne de 15 000 FCFA par chauffeur actif et par mois (remplacée en production par la marge mesurée).

Un prospecteur inscrit 20 chauffeurs : 15 sont activés, 10 atteignent la rétention.

| Ligne | Calcul | Montant |
| --- | --- | --- |
| Primes d'activation | 15 × 2 000 | 30 000 FCFA |
| Primes de rétention | 10 × 3 000 | 30 000 FCFA |
| Bonus de palier (11–25 activés) | 20 % × 60 000 | 12 000 FCFA |
| **Total primes du mois** |  | **72 000 FCFA** |
| Commission récurrente (3 mois suivants) | 10 × 15 000 × 10 % × 1,0 | 15 000 FCFA/mois |

Coût par chauffeur retenu : (2 000 + 3 000) × 1,2 + 3 × 1 500 = **10 500 FCFA** pour 45 000 FCFA de marge sur 3 mois (≈ 23 %). Cet exemple sert de **cas de test** (section 14).

### 6.6 Anti-fraude

- Unicité sur téléphone, permis et pièce d'identité, stockés sous forme d'empreinte HMAC-SHA256 (clé secrète) en plus de la valeur chiffrée.
- Photos prises dans l'app uniquement (pas d'import galerie), avec géolocalisation et horodatage.
- Validation humaine avant toute création de profil Yango et toute prime.
- Alertes : taux d'activation anormalement bas, inscriptions en rafale (> N par heure), plusieurs dossiers sur le même appareil ou la même position.

### 6.7 Paiement

Calcul automatique le 1er de chaque mois à 03:00, relevé consultable par le prospecteur, validation par l'administrateur, paiement mobile money. Compensation possible avec une dette si le prospecteur est aussi chauffeur (écriture de compensation dans le journal).

## 7. Architecture technique

| Couche | Choix | Remarques |
| --- | --- | --- |
| Backend | Spring Boot 3, Java 21, **Spring Modulith** | Modules : `chauffeur`, `credit`, `fidelite`, `promotion`, `prospection`, `paiement`, `notification`, `reporting`, `yango`. Frontières vérifiées par test ; communication inter-modules par événements |
| Base de données | PostgreSQL 16 | Flyway, montants `BIGINT`, règles en `JSONB`, journal en insertion seule |
| Authentification | Keycloak (OIDC) | Rôles ADMIN, GESTIONNAIRE, CHAUFFEUR, PROSPECTEUR, SUPERVISEUR. Connexion chauffeur/prospecteur par téléphone + OTP SMS via un **authenticator Keycloak personnalisé** (module `keycloak-otp-sms`) branché sur le fournisseur SMS |
| Résilience | Resilience4j | Retry, rate limiter, circuit breaker sur `yango`, `paiement`, `notification` |
| Traitements planifiés | Spring Scheduler + ShedLock | Synchronisations Yango, polling des transactions, retenues, relances, niveaux, promotions, commissions |
| Application mobile | Flutter, **Riverpod**, go_router, dio, freezed | Une app, espaces par rôle ; mode hors ligne (stockage local chiffré) pour les inscriptions |
| Back-office | Flutter Web | Partage des modèles et du client API (généré depuis l'OpenAPI du backend) |
| Paiements | Agrégateur mobile money (CinetPay ou PayDunya) | Webhooks signés, idempotence par référence |
| Notifications | FCM, SMS (fournisseur local), WhatsApp Business | File d'envoi avec tentatives |
| Fichiers | MinIO (S3) | Chiffrement au repos, URLs signées à durée courte |
| Observabilité | Logs JSON, Actuator, Prometheus/Grafana (optionnel) | Métriques : appels Yango (latence, 429), jobs, recharges en échec |
| Déploiement | Docker Compose sur VPS, GitHub Actions | Nginx reverse proxy, sauvegardes PostgreSQL quotidiennes chiffrées |

**Points clés**

- Toute opération d'argent est transactionnelle et idempotente (clé d'idempotence côté client mobile, côté agrégateur et côté Yango).
- Les appels Yango ne sont jamais faits dans une transaction SQL ouverte : pattern **outbox** (table `operation_yango`), un job envoie, un autre interroge le statut.
- `activite_journaliere` est la source unique des modules fidélité, promotion et prospection.

## 8. Modèle de données

| Table | Champs principaux | Rôle |
| --- | --- | --- |
| `chauffeur` | id, yango_driver_id (unique), nom, telephone, statut, work_status_yango, work_rule_id, niveau, plafond_personnalise, retenue_autorisee, prospecteur_id, parrain_id, date_inscription, maj_yango_le | Fiche chauffeur |
| `vehicule` | id, chauffeur_id, yango_car_id, immatriculation, marque, modele | Lecture seule depuis Yango |
| `avance` | id, chauffeur_id, montant, statut, date_echeance, valide_par, operation_yango_id | Une dette |
| `echeance` | id, avance_id, montant, date_echeance, statut | Échéancier |
| `remboursement` | id, chauffeur_id, montant, canal (ESPECES, WAVE, ORANGE, MTN, MOOV, RETENUE_YANGO), reference, encaisse_par, date | Paiement reçu |
| `imputation` | remboursement_id, echeance_id, montant | Lien FIFO |
| `ecriture_journal` | id, compte, sens, montant, type_operation, ref_operation, cree_le, cree_par | Journal immuable |
| `solde_chauffeur` | chauffeur_id, encours, en_attente, maj_le | Projection pour le crédit disponible |
| `operation_yango` | id, type (TOPUP, RETENUE, BONUS, REFERAL, CREATION_PROFIL, CHANGEMENT_REGLE), chauffeur_id, montant, idempotency_token (unique), yango_id, version, statut (A_ENVOYER, EN_COURS, SUCCES, ECHEC), tentatives, derniere_erreur, payload JSONB | Outbox vers Yango |
| `sync_etat` | flux, curseur, fenetre_debut, fenetre_fin, dernier_succes, derniere_erreur | Suivi des synchronisations |
| `course_yango` | order_id (PK), chauffeur_id, statut, booked_at, ended_at, prix, mode_paiement, categorie | Commandes brutes (upsert) |
| `transaction_yango` | id (PK), chauffeur_id, categorie_id, montant, event_at, order_id, description | Transactions brutes (upsert) |
| `categorie_transaction_yango` | id, nom, groupe, usage (COMMISSION_PARC, TOPUP, BONUS, AUTRE) | Paramétrage |
| `regle_travail_yango` | id, nom, actif | Copie de `driver-work-rules` |
| `activite_journaliere` | chauffeur_id, date, nb_courses_terminees, nb_annulees, heures_connexion, revenu_brut, marge_partenaire | Source des calculs |
| `niveau_fidelite` | code, seuil_courses, plafond_credit, delai_jours, multiplicateur_points, work_rule_id | Paramétrage des niveaux |
| `historique_niveau` | chauffeur_id, niveau, mois | Suivi |
| `regle_promotion` | id, code, type, cible, conditions, recompense (JSONB), budget_max, budget_consomme, plafond_par_chauffeur, cumulable, priorite, actif, debut, fin | Moteur de règles |
| `recompense` | id, chauffeur_id, regle_id, periode, montant, points, statut, operation_yango_id | Récompense attribuée |
| `mouvement_points` | id, chauffeur_id, points, motif, ref | Solde de points |
| `prospecteur` | id, nom, telephone, superviseur_id, statut, type | Fiche prospecteur |
| `inscription_prospect` | id, prospecteur_id, chauffeur_id, statut, documents, geoloc, empreintes, appareil_id, date | Pipeline |
| `bareme_prospection` | id, version, prime_activation, prime_retention, taux_recurrent, paliers JSONB, actif_depuis | Barème versionné |
| `commission_prospecteur` | id, prospecteur_id, chauffeur_id, type, montant, mois, statut, bareme_version | Ligne de commission |
| `paiement_prospecteur` | id, prospecteur_id, mois, total, statut, reference | Relevé |
| `notification` | id, destinataire, canal, gabarit, statut, tentatives | File d'envoi |
| `consentement` | utilisateur_id, type (PROMO_SMS, PROMO_WHATSAPP), valeur, date | Consentements |
| `audit_log` | id, utilisateur, action, entite, avant, apres, date | Traçabilité |

Le barème de prospection est versionné : une commission est toujours calculée avec le barème en vigueur à la date d'inscription.

## 9. API REST principales

Préfixe `/api/v1`, jeton Keycloak, documentation OpenAPI générée (springdoc). Toutes les requêtes `POST` d'argent acceptent l'en-tête `Idempotency-Key`. Erreurs au format RFC 7807 (`application/problem+json`), messages en français.

| Méthode | Ressource | Description | Rôles |
| --- | --- | --- | --- |
| GET | `/chauffeurs` | Liste filtrée (statut, niveau, en retard, work_status) | ADMIN, GESTIONNAIRE |
| GET | `/chauffeurs/{id}/situation` | Encours, plafond, crédit disponible, niveau, points, solde Yango | Tous (chauffeur : lui-même) |
| PATCH | `/chauffeurs/{id}/credit` | Plafond personnalisé, retenue autorisée | ADMIN |
| POST | `/avances` | Demande d'avance | CHAUFFEUR, GESTIONNAIRE |
| POST | `/avances/{id}/validation` | Valider ou refuser | GESTIONNAIRE |
| POST | `/avances/{id}/annulation` | Remise de dette avec motif | ADMIN |
| POST | `/remboursements` | Remboursement espèces | GESTIONNAIRE |
| POST | `/paiements/mobile-money/initier` | Lien de paiement | CHAUFFEUR |
| POST | `/paiements/webhook` | Confirmation agrégateur | Système (signature vérifiée) |
| GET | `/dettes/en-retard` | Dettes en retard avec ancienneté | ADMIN, GESTIONNAIRE |
| CRUD | `/promotions` | Règles de promotion | ADMIN |
| GET | `/promotions/actives` | Promotions du chauffeur connecté avec progression | CHAUFFEUR |
| POST | `/recompenses/{id}/validation` | Valider une récompense | GESTIONNAIRE |
| POST | `/points/echange` | Échanger des points | CHAUFFEUR |
| POST | `/prospects` | Inscrire un chauffeur | PROSPECTEUR |
| POST | `/prospects/{id}/validation` | Valider (déclenche la création Yango) ou rejeter | GESTIONNAIRE, SUPERVISEUR |
| GET | `/prospecteurs/me/gains` | Gains, pipeline, historique | PROSPECTEUR |
| POST | `/commissions/calcul?mois=2026-11` | Lancer le calcul mensuel | ADMIN |
| GET | `/rapports/tableau-de-bord` | Indicateurs | ADMIN |
| GET | `/yango/sync` | État des synchronisations et des opérations en échec | ADMIN |
| POST | `/yango/sync/{flux}` | Forcer une synchronisation | ADMIN |
| POST | `/yango/operations/{id}/relance` | Relancer une opération en échec | ADMIN |
| GET | `/yango/regles-travail` | Règles de travail disponibles | ADMIN |

## 10. Écrans

Les maquettes sont livrées dans un fichier de design séparé.

**Espace chauffeur** : accueil (dette, crédit disponible, prochaine échéance, état de la retenue automatique, niveau et progression, points) ; demander une recharge (montant borné, suivi « recharge en cours / effectuée ») ; rembourser (mobile money, partiel ou total) ; historique (avances, remboursements, retenues, récompenses) ; promotions (objectifs avec barre de progression alimentée par les courses réelles) ; parrainage.

**Espace prospecteur** : tableau de bord (gains, inscrits / activés / retenus, palier) ; nouvelle inscription (hors ligne) ; pipeline (statut Yango du chauffeur, courses réalisées, ce qui manque pour la prochaine prime) ; relevés.

**Back-office** : tableau de bord ; chauffeurs (fiche avec solde Yango, statut, règle de travail, historique de transactions Yango) ; avances (file de validation, recharges en cours/échec) ; recouvrement ; promotions ; prospection ; **intégration Yango** (état des synchros, opérations en échec, correspondance catégories et règles de travail) ; paramètres.

## 11. Sécurité et conformité

- Contrôle d'accès par rôle, double validation pour les avances au-dessus d'un seuil et pour toute annulation.
- Journal immuable et `audit_log` sur toutes les actions sensibles, y compris chaque appel d'écriture Yango.
- Clés Yango : rôle « Directeur » requis pour les générer ; stockage hors dépôt, rotation documentée ; aucune clé dans les logs.
- **Données personnelles** : loi ivoirienne n° 2013-450 (pièces d'identité, téléphones, géolocalisation). Formalités auprès de l'ARTCI, information des chauffeurs et prospecteurs, durée de conservation limitée, chiffrement des documents. Les données importées de Yango sont limitées aux champs nécessaires (projection `fields` dans `driver-profiles/list`).
- **Consentement** pour les messages promotionnels, distinct des relances de remboursement.
- **Cadre contractuel** : convention d'avance signée par le chauffeur (plafond, délais, frais éventuels, **autorisation explicite de retenue sur son solde Yango**) ; contrat de prestation pour le prospecteur. Frais, pénalités et statut des prospecteurs à valider avec un juriste ou comptable local.
- Paiements : signature des webhooks, rapprochement quotidien avec l'agrégateur **et avec `transactions/list` Yango** (toute opération `SUCCES` interne doit apparaître chez Yango, et inversement pour les transactions créées par l'API).
- Sauvegardes quotidiennes chiffrées, test de restauration mensuel.

## 12. Découpage en lots

| Lot | Contenu | Durée indicative |
| --- | --- | --- |
| Lot 0 — Socle | Dépôt, CI, Docker Compose, Keycloak + OTP, module `yango` (client, stubs WireMock, synchronisation chauffeurs, règles de travail, catégories), journal comptable | 1,5 semaine |
| Lot 1 — Dettes | Avances, recharge via API (outbox + polling), remboursement espèces, **retenue automatique**, plafonds, relances push/SMS, synchronisation commandes et transactions, `activite_journaliere`, back-office de base, app chauffeur | 6 semaines |
| Lot 2 — Prospection | Espace prospecteur, inscription hors ligne, validation, création du profil Yango, barème, commissions, relevés | 4 semaines |
| Lot 3 — Fidélisation | Niveaux (avec règles de travail), moteur de règles, bonus et parrainage versés sur le solde Yango, points, cashback | 4 semaines |
| Lot 4 — Paiements et pilotage | Mobile money, WhatsApp, supply-hours, tableaux de bord avancés, rapprochements automatiques | 3 semaines |

**Questions à trancher avant le lot 1**

- La clé API du parc a-t-elle le droit de créer des transactions v3 (recharge et retenue) ? Un test réel d'une recharge de 100 FCFA suivie d'une retenue de 100 FCFA tranchera.
- Une recharge par API est-elle débitée du solde du parc chez Yango, et avec quels frais éventuels ?
- Quelle(s) catégorie(s) de transaction correspondent à la commission partenaire ?
- Quel solde plancher laisser au chauffeur lors d'une retenue (lié au `balance_limit` du compte) ?
- Les chauffeurs remboursent-ils surtout en espèces ou par mobile money ? Acceptent-ils la retenue automatique ?
- Nombre de prospecteurs et de gestionnaires au démarrage ; fournisseur SMS retenu.

## 13. Consignes pour Claude Code

- Travailler **lot par lot**, dans l'ordre ; ne pas commencer un lot avant que les critères du précédent passent.
- Créer au démarrage un `CLAUDE.md` à la racine reprenant : commandes de build/test, structure, conventions ci-dessous.
- Structure du dépôt (monorepo) :
  - `backend/` (Spring Boot, Maven, un package par module Modulith)
  - `keycloak/` (realm exporté + module `keycloak-otp-sms`)
  - `mobile/` (Flutter, app + back-office web via cibles séparées, package partagé `packages/api_client`)
  - `infra/` (Docker Compose, Nginx, scripts de sauvegarde)
  - `docs/` (ce cahier, ADR, OpenAPI exporté)
- Code et identifiants métier en français cohérents avec ce document (`avance`, `remboursement`…), code technique en anglais accepté.
- Ne jamais appeler la vraie Fleet API en test : stubs **WireMock** construits à partir des schémas documentés (section 3.2), avec scénarios `in_progress → success`, `fail`, 403, 429, 409.
- Le client Yango est derrière une interface (`YangoFleetClient`) avec une implémentation HTTP et une implémentation « manuelle » (repli section 3.3).
- Aucune valeur métier en dur : plafonds, délais, seuils, barèmes, horaires de jobs en base ou en configuration.
- Migrations Flyway uniquement ; jamais de `ddl-auto=update`.
- Commits petits et explicites ; une PR par lot avec la checklist de la section 14 cochée.
- En cas d'ambiguïté non couverte ici : choisir l'option la plus simple et sûre pour l'argent, et la consigner dans `docs/adr/`.

## 14. Critères d'acceptation et tests

**Tests obligatoires**

- Unitaires : calcul du crédit disponible, FIFO, machine à états, moteur de règles, coefficient qualité, calcul des commissions (l'exemple 6.5 doit donner exactement 72 000 FCFA et 15 000 FCFA/mois).
- Intégration : Testcontainers PostgreSQL + Keycloak, WireMock pour Yango et l'agrégateur.
- Architecture : test Spring Modulith de vérification des modules.
- Couverture minimale de 80 % sur les modules `credit`, `promotion`, `prospection`, `yango`.

**Scénarios d'acceptation (extraits, format Étant donné / Quand / Alors)**

1. Étant donné un chauffeur Bronze sans dette, quand il demande 12 000 FCFA, alors la demande est refusée (crédit disponible 10 000).
2. Étant donné deux demandes simultanées de 6 000 FCFA pour un plafond de 10 000, alors une seule est acceptée.
3. Étant donné une avance validée, quand Yango renvoie `fail`, alors aucune dette ni écriture n'est créée et le gestionnaire est alerté.
4. Étant donné une recharge envoyée et une coupure réseau, quand le job renvoie la requête, alors le même `X-Idempotency-Token` est utilisé et une seule recharge existe chez Yango.
5. Étant donné une échéance due de 5 000 FCFA, un solde Yango de 3 000 et un plancher de 1 000, quand la retenue s'exécute, alors 2 000 FCFA sont retenus avec `balance_min = 3 000`, et l'échéance passe `PARTIELLEMENT_REMBOURSEE`.
6. Étant donné deux avances ouvertes, quand un remboursement de montant supérieur à la première arrive, alors la première est soldée et le reste imputé sur la seconde.
7. Étant donné un chauffeur passé `fired` avec une dette ouverte, alors la dette passe en `CONTENTIEUX` à la synchronisation suivante.
8. Étant donné une promotion dont le budget restant est 2 000 FCFA, quand trois chauffeurs y ont droit à 2 000 FCFA, alors une seule récompense est créée.
9. Étant donné un prospecteur dont un chauffeur est déclaré frauduleux après paiement, alors une ligne de commission négative apparaît au relevé suivant.
10. Le contrôle nocturne `solde_chauffeur` = somme du journal ne remonte aucun écart sur un jeu de 1 000 opérations aléatoires.

**Définition de « terminé » pour un lot** : tests verts en CI, migrations rejouables sur base vide, OpenAPI à jour, `docker compose up` démarre l'ensemble, `CLAUDE.md` et ADR à jour.
