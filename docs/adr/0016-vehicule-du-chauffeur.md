# ADR 0016 — Véhicule du chauffeur : affichage et changement par la plaque

- Statut : accepté — 27 novembre 2026. Étend le périmètre V1 du cahier (§1 et §3.2 : véhicules en lecture seule,
  `car-bindings` non utilisé), à la demande du métier.

## Contexte
L'accueil du chauffeur doit montrer son véhicule et lui permettre d'en changer. Chez Yango, un changement se fait
en deux temps : détacher le véhicule actuel, puis lier le nouveau.

## Décisions

### Affichage
- `GET /api/v1/chauffeurs/moi/vehicule` : véhicule courant (plaque, marque, modèle), `204` s'il n'en a pas.
- La source est la table `vehicule`, alimentée par la synchronisation des profils. Elle ne garde plus que le
  véhicule que Yango lie au chauffeur : l'ancien est supprimé quand le profil en change (auparavant il restait au
  nom du chauffeur).

### Changement : `PUT /api/v1/chauffeurs/moi/vehicule` (`ChangerVehiculeUseCase`)
1. Le chauffeur saisit la **plaque** d'un véhicule du parc.
2. Recherche chez Yango : `POST /v1/parks/cars/list` avec `query.text` = la plaque. La recherche étant large,
   seule une plaque identique est retenue (`Immatriculations` : sans espaces, tirets ni casse).
3. Tout véhicule du parc peut être pris, quel que soit son statut chez Yango (`working`, `repairing`…) et même
   s'il est déjà lié à un autre chauffeur : un véhicule peut être partagé. Seuls refus : plaque inconnue,
   véhicule déjà le sien. (Révisé le 27 novembre 2026 : la première version n'acceptait qu'un véhicule `no_driver`
   ou `not_working`.)
4. `DELETE /v1/parks/driver-profiles/car-bindings` pour l'ancien véhicule (s'il y en a un), puis
   `PUT /v1/parks/driver-profiles/car-bindings` pour le nouveau (`park_id`, `driver_profile_id`, `car_id`).
5. Succès : table `vehicule` mise à jour et changement tracé dans `audit_log` (`CHANGEMENT_VEHICULE`).
- Plafond (27 décembre 2026) : 5 changements aboutis par chauffeur sur 24 h glissantes
  (`changement-vehicule.changements-par-jour`), au-delà `TROP_DE_CHANGEMENTS`, sans appel à Yango. Ceux faits par son
  prospecteur comptent, ceux de la gestion et du Control room non ; ni la gestion ni le prospecteur ne sont bloqués.

### Historique des véhicules
- Table `changement_vehicule` (migration V13) : ancien et nouveau véhicule (plaque, marque, modèle figés au moment
  du changement), date et origine.
  - `APPLICATION` : changement fait par le chauffeur (`ChangerVehiculeUseCase`), dans la même transaction que la
    mise à jour du véhicule.
  - `YANGO` : changement fait chez Yango (Control room), détecté par la synchronisation quand le véhicule d'un
    chauffeur déjà connu change ou lui est retiré. Le premier véhicule d'un chauffeur importé n'en crée pas.
- Exposé dans `GET /chauffeurs/{id}/historique` (`changementsVehicule`, du plus récent au plus ancien) ; onglet
  « Véhicules » de l'historique mobile.

### Appel direct plutôt qu'outbox
Aucun argent n'est en jeu, les deux appels sont idempotents (rejouables par le retry du client) et le chauffeur
attend la réponse. Les appels se font hors transaction, comme la règle des cas d'usage qui appellent Yango.
- Si la liaison du nouveau véhicule échoue après le détachement, l'ancien est relié aussitôt ; l'échec de cette
  remise est journalisé en erreur (le chauffeur resterait sans véhicule chez Yango).
- Panne Yango (réseau, 429, 5xx) : `YANGO_INDISPONIBLE` ; refus (4xx) : `CHANGEMENT_VEHICULE_REFUSE`.
- Mode « saisie manuelle » (clé sans droit d'écriture) : `CHANGEMENT_VEHICULE_MANUEL`, le gestionnaire fait le
  changement dans le Control room.
- Pas de validation au back-office : le changement est immédiat.

## Conséquences
- Le chauffeur peut prendre n'importe quel véhicule du parc dont il connaît la plaque.
- Table `vehicule` : unicité sur (chauffeur, véhicule) et non plus sur le véhicule seul (migration V12), pour
  qu'un véhicule partagé reste lié à chacun de ses chauffeurs, y compris à la synchronisation.
- Stubs WireMock communs : `vehicules.json` (25 véhicules dont 5 `no_driver`) et `car-bindings.json`.
