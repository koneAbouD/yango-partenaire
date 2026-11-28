# ADR 0025 — Création sans validation, par prospecteur

- Statut : accepté — 28 novembre 2026. Complète les ADR 0019 (dossier), 0023 et 0024 (véhicules).

## Contexte
Le métier veut faire confiance à certains prospecteurs : leurs chauffeurs et leurs nouveaux véhicules partent
chez Yango sans attendre la gestion ; pour les autres, la validation reste la règle.

## Décisions
- Interrupteur « Création sans validation » par prospecteur (`prospecteur.creation_directe`, V20), réglé par
  l'administrateur dans la page Prospecteurs (`PATCH /api/v1/prospecteurs/{id}/creation-directe`), tracé dans
  l'audit. Désactivé par défaut.
- **Chauffeurs** — prospecteur autorisé : le dossier est validé d'office dès que la photo du permis (seule pièce
  obligatoire) est reçue, s'il ne porte **aucun signal anti-fraude** ; la création du profil chez Yango part
  aussitôt. Pas d'alerte « dossier à valider ». Un dossier avec un signal reste dans la file de validation.
  Une photo facultative manquante peut encore être ajoutée après la validation d'office (jamais remplacée).
- **Véhicules** — le contrôle porte sur l'**ajout d'un nouveau véhicule** :
  - prospecteur autorisé : créé chez Yango et lié au chauffeur, sans délai (ADR 0024) ;
  - sinon : une demande (`demande_vehicule`) est enregistrée, la gestion alertée (`VEHICULE_A_VALIDER`) ; aucun
    appel à Yango avant que la gestion l'accepte (page Véhicules, « Demandes des prospecteurs » :
    `POST /api/v1/vehicules/demandes/{id}/acceptation|refus`). Acceptée, le véhicule est créé et lié comme un
    ajout du back-office ; refusée, avec un motif que le prospecteur voit sur le profil du chauffeur.
  - une plaque déjà dans le parc ou déjà demandée est refusée d'emblée.
- **Affectations** d'un véhicule du parc par sa plaque : toujours directes, pour tout prospecteur, tracées dans
  l'audit et notifiées au chauffeur et aux autres chauffeurs du véhicule (ADR 0018).

## Conséquences
- Un prospecteur autorisé engage le parc Yango sans contrôle a priori : l'audit et les alertes de l'ADR 0018
  restent le filet. Retirer l'autorisation n'annule rien de ce qui a déjà été créé.
