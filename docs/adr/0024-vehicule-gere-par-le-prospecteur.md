# ADR 0024 — Le prospecteur gère le véhicule de ses chauffeurs

- Statut : accepté — 28 novembre 2026. Modifie l'ADR 0019 (l'étape « véhicule » quitte le formulaire
  d'inscription de l'application) ; s'appuie sur les ADR 0016, 0022 et 0023.

## Contexte
Le métier préfère un formulaire d'inscription court et un véhicule géré après coup, une fois le chauffeur créé chez
Yango : le prospecteur affecte un véhicule du parc ou en ajoute un nouveau.

## Décisions
- Formulaire d'inscription (application) : trois étapes, identité, permis, photo du permis. Plus d'étape
  véhicule. L'API garde le champ `vehicule` facultatif du dossier (le back-office s'en sert, ADR 0023).
- « Mes chauffeurs » (accueil du prospecteur) : chaque carte ouvre le profil du chauffeur
  (`GET /api/v1/prospecteurs/me/chauffeurs/{inscription}`) : dossier, niveau, statut Yango, véhicule actuel ;
  téléphone masqué.
- Deux actions, une fois le profil créé chez Yango (sinon `422 PROFIL_NON_CREE`) :
  - affecter un véhicule du parc par sa plaque (`PUT …/vehicule`) : `ChangerVehiculeUseCase`, recherche
    tolérante (ADR 0022), ancien véhicule détaché, historique et alertes (ADR 0018) ;
  - ajouter un nouveau véhicule (`POST …/vehicules`) : `GererVehiculesParcUseCase`, créé chez Yango puis lié
    (ADR 0023).
- Seulement les chauffeurs inscrits par ce prospecteur : un autre dossier est introuvable (`404`).
  `ChauffeursDuProspecteurUseCase` porte ce contrôle.

## Conséquences
- Le chauffeur est prévenu par notification de chaque changement de véhicule, y compris par son prospecteur.
- Un prospecteur peut créer des véhicules dans le parc Yango ; l'audit garde la trace de chaque ajout.
