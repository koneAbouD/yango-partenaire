# ADR 0031 — Consulter et modifier un véhicule du parc depuis le back-office

- Statut : accepté — 29 novembre 2026. Complète les ADR 0021 (copie du parc), 0022 (plaque), 0023 (ajout) et 0030.

## Contexte
La gestion doit voir le détail d'un véhicule du parc et corriger une erreur (plaque, marque, couleur…) ou le
mettre au garage, sans passer par le Control room de Yango.

## Décisions

### Consultation : `GET /api/v1/vehicules/{yangoCarId}` (ADMIN, GESTIONNAIRE, SUPERVISEUR)
- Lue chez Yango (`GET /v2/parks/vehicles/car?vehicle_id=`), qui fait foi : plaque, marque, modèle, année, couleur,
  boîte, statut, indicatif. Depuis la base : chauffeurs liés (`chauffeurs` : identifiant, nom, téléphone masqué,
  statut) et historique des affectations (`historique` : prises et départs tirés de `changement_vehicule`, 50 au
  plus, du plus récent au plus ancien, avec leur origine). La lecture met à jour la copie locale du parc.
- Yango injoignable ou mode manuel : la copie locale suffit (`aJour = false`, sans boîte ni indicatif). Véhicule
  inconnu de Yango : `404`.

### Modification : `PATCH /api/v1/vehicules/{yangoCarId}` (ADMIN, GESTIONNAIRE)
- Champs : marque, modèle, année, couleur (liste fermée), plaque, boîte, statut parmi `working` (en service),
  `not_working` (hors service), `repairing` (au garage). Absent ou vide : inchangé ; identique à Yango : ignoré
  (aucun `PUT` si rien ne change). Mêmes contrôles que l'ajout (ADR 0020, `Immatriculations.valide`).
- Plaque portée par un autre véhicule du parc (copie locale puis Yango, ADR 0022) : `VEHICULE_EXISTANT`.
- Le `PUT /v2/parks/vehicles/car` n'accepte que le corps complet : `GET` puis `PUT` du même corps où seuls les
  champs modifiés sont remplacés (`vehicle_specifications.brand|model|year|color|transmission`,
  `vehicle_licenses.licence_plate_number`, `park_profile.status`) ; VIN, équipements, indicatif et autres
  champs repartent tels que Yango les a donnés. L'indicatif (`callsign`, la plaque à la création) n'est pas
  changé avec la plaque : il identifie le véhicule dans le parc.
- Appel **direct**, hors transaction, comme l'ADR 0026 : pas d'argent, `PUT` idempotent, le gestionnaire attend.
  Après succès, le véhicule est relu chez Yango (repli : la modification envoyée), puis copie locale, véhicules
  des chauffeurs liés (plaque, marque, modèle de l'accueil) et audit `VEHICULE_MODIFIE` (avant / après des seuls
  champs modifiés) dans une transaction.
- Refus de Yango : `MODIFICATION_VEHICULE_REFUSEE` avec son message ; panne : `YANGO_INDISPONIBLE` ; mode manuel :
  `MODIFICATION_VEHICULE_MANUELLE`. Rien ne change en base.

### Back-office
Page « Véhicules » : une ligne ouvre la fiche `/gestion/vehicules/{yangoCarId}`, construite comme la fiche chauffeur
(carte d'identité avec plaque, modèle et statut ; indicateurs ; actions « Modifier » — ADMIN, GESTIONNAIRE — et
« Relire chez Yango » ; chauffeurs liés et historique côte à côte, chaque ligne menant à la fiche du chauffeur ;
avertissement si la fiche vient de la copie locale, modification alors bloquée). « Modifier » ouvre le formulaire
prérempli ; seuls les champs changés sont retenus.

## Conséquences
- Les chauffeurs liés ne sont pas notifiés d'une correction de plaque ; la synchronisation nocturne aligne de
  toute façon la copie locale sur Yango.
