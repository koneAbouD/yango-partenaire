# ADR 0023 — Ajouter un chauffeur et un véhicule depuis le back-office

- Statut : accepté — 28 novembre 2026. Complète les ADR 0017 (validation), 0019 (dossier, véhicule apporté),
  0021 (copie du parc) et 0022 (recherche par plaque).

## Contexte
La gestion doit pouvoir inscrire un chauffeur venu à l'agence et ajouter un véhicule au parc sans passer par un
prospecteur ni par le Control room de Yango.

## Décisions

### Chauffeur : dossier validé d'office
- `POST /api/v1/chauffeurs` (ADMIN, GESTIONNAIRE), même corps qu'un dossier de prospecteur (identité, permis,
  véhicule facultatif). `AjouterChauffeurUseCase` enregistre le dossier **sans prospecteur**
  (`inscription_prospect.saisi_par`, V19 ; contrainte : un prospecteur ou un auteur) puis le valide dans la même
  transaction : la création du profil Yango, puis du véhicule apporté, part par l'outbox comme pour tout dossier.
- Mêmes contrôles que pour un prospecteur : saisies (ADR 0020), permis non expiré, doublon de dossier et doublon
  dans le parc. Pas de signaux anti-fraude ni d'alerte de file ; **aucune commission** (pas de prospecteur).
- La photo du permis n'est pas exigée pour un dossier saisi par la gestion : l'original a été vu, et la saisie
  est tracée (auteur, validation dans l'audit). Un renvoi du même dossier (même identifiant) ne refait rien.
- L'application ouvre ensuite le dossier dans « Inscriptions » pour suivre la création chez Yango.

### Véhicule : au parc, lien facultatif
- Page « Véhicules » (Opérations) : copie locale du parc (`GET /api/v1/vehicules?q=`, ADMIN, GESTIONNAIRE,
  SUPERVISEUR), recherche par plaque sans ponctuation, marque ou modèle, chauffeurs liés.
- `POST /api/v1/vehicules` (ADMIN, GESTIONNAIRE) : saisie contrôlée (`VehiculeACreer.saisi`) ; plaque déjà dans le
  parc (`RechercheVehiculeService`) refusée (`VEHICULE_EXISTANT`) ; sinon création chez Yango
  (`POST /v2/parks/vehicles/car`, jeton d'idempotence dérivé de la plaque : un double envoi ne crée qu'un
  véhicule), ajout à la copie locale, audit `VEHICULE_AJOUTE`. Appel direct, hors transaction (pas d'argent, le
  gestionnaire attend la réponse).
- Chauffeur choisi : le véhicule lui est lié par `ChangerVehiculeUseCase` (ancien véhicule détaché, historique,
  alertes de l'ADR 0018). Raccourci « Nouveau véhicule » sur la fiche d'un chauffeur.
- Mode manuel de la Fleet API : refus explicite (`VEHICULE_MANUEL`), le véhicule se crée dans le Control room.

## Conséquences
- Les rapports de prospection ignorent les dossiers sans prospecteur ; la liste des inscriptions les montre avec
  les autres.
- La couleur d'un véhicule de la copie locale est celle de Yango (libellé russe) ou le code de l'application pour
  un véhicule créé ici ; l'application affiche les deux en français.
