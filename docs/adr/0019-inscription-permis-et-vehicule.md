# ADR 0019 — Inscription : le permis sert de pièce d'identité, véhicule apporté facultatif

- Statut : accepté — 27 novembre 2026. Modifie la section 6.2 du cahier (pièces du dossier) et étend, pour ce seul
  cas, la gestion des véhicules que le cahier laissait en lecture seule (section 1, hors périmètre V1).

## Contexte
Le métier simplifie la saisie d'un chauffeur : le permis de conduire tient lieu de pièce d'identité, et seule sa
photo est exigée. Le chauffeur peut en revanche apporter son véhicule, qu'il faut ajouter au parc et lui lier.

## Décisions

### Pièces du dossier
- Trois étapes obligatoires : identité (prénom, nom, téléphone), permis (numéro et dates), photo du permis.
- Le numéro d'une autre pièce d'identité devient facultatif (`numeroPiece`, colonnes `piece_chiffree` et
  `empreinte_piece` nullables, V17). L'unicité repose sur le téléphone et le permis ; l'empreinte de la pièce n'est
  comparée que si elle existe.
- `TypeDocument.OBLIGATOIRES` = `PERMIS`. La photo du chauffeur est facultative ; celles de la pièce et du véhicule
  ne sont plus proposées (les types restent pour les dossiers existants). La position du dossier est celle de la
  photo du permis.

### Véhicule apporté (étape facultative)
- Saisie : marque, modèle, année (1990 à l'année suivante), couleur (liste fermée de Yango), plaque, boîte de
  vitesses. Contrôle et normalisation dans `VehiculeACreer.saisi` ; colonnes `vehicule_*` de `inscription_prospect`.
- Après la création du profil (`TraiterCreationProfilUseCase`), une opération d'outbox `CREATION_VEHICULE` est
  planifiée (jeton `vehicule-<inscription>`). À l'envoi :
  1. `cars/list` avec la plaque : un véhicule du parc portant déjà cette plaque est repris (pas de doublon, y
     compris si une première réponse s'est perdue) ;
  2. sinon `POST /v2/parks/vehicles/car` (`X-Idempotency-Token`), indicatif = plaque, statut `working` ;
  3. `PUT car-bindings` pour lier le véhicule au chauffeur.
- Succès : le véhicule devient celui du chauffeur et le dossier garde son identifiant Yango. Échec : le profil
  reste créé, le dossier garde le motif (`vehicule_erreur`) et la gestion est alertée (`VEHICULE_INSCRIPTION_ECHEC`).
  Mode manuel : saisie manuelle demandée, comme pour le profil.
- Couleurs : les libellés russes attendus par la Fleet API ne vivent que dans `CouleursYango` (infrastructure).

## Conséquences
- Le corps de `POST /v2/parks/vehicles/car` est conforme à la documentation Fleet API fournie par le métier
  (`park_profile.callsign` et `status`, `vehicle_licenses.licence_plate_number`, `vehicle_specifications.brand`,
  `model`, `color` — liste russe —, `year`, `transmission` ; réponse `vehicle_id`) ; les stubs WireMock en sont
  issus (tests : `StubsYango.CREATION_VEHICULE` ; simulateur commun : `creation-vehicule.json`, identifiant
  `car-…` aléatoire, jeton d'idempotence exigé). Les champs propres à la Russie (VIN, certificat d'immatriculation) ne sont pas envoyés.
- `POST /v2/parks/contractors/driver-profile` accepte aussi un `car_id` : créer le véhicule avant le profil
  éviterait l'appel `car-bindings`. Écarté : un refus du véhicule bloquerait alors la création du chauffeur.
- Les dossiers déjà soumis avec une pièce d'identité restent lisibles (numéro et photo affichés au back-office).

> Révisé le 28 novembre 2026 (ADR 0024) : l'application n'a plus d'étape véhicule ; le prospecteur gère le véhicule
> depuis le profil du chauffeur. Le champ `vehicule` du dossier reste accepté par l'API (back-office).
