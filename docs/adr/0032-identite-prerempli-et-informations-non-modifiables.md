# ADR 0032 — Formulaires préremplis et informations non modifiables

- Statut : accepté — 29 novembre 2026. Complète les ADR 0026 (modification d'un chauffeur) et 0031 (véhicule).

## Contexte
Le formulaire « Modifier le chauffeur » du back-office n'affichait pas le numéro du permis, ni, pour un chauffeur
du parc, les dates du permis et de naissance : la fiche locale ne les porte pas (le numéro est chiffré dans le
dossier, et un chauffeur importé ne les a que chez Yango). La gestion ne savait pas non plus quelles informations
le formulaire laisse de côté.

## Décisions
- `GET /api/v1/chauffeurs/{id}/identite` (ADMIN, GESTIONNAIRE) lit le profil chez Yango
  (`GET /v2/parks/contractors/driver-profile`, `person`) : nom, téléphone, numéro et pays du permis, délivrance,
  expiration, naissance, début de conduite. Yango fait foi, comme pour la modification qui suit.
- Données personnelles en clair : chaque lecture est tracée (`IDENTITE_LUE`, auteur, sans les valeurs) et n'est
  faite qu'à l'ouverture du formulaire, jamais avec la fiche. Pas de profil Yango : `PROFIL_YANGO_ABSENT` ;
  panne : `YANGO_INDISPONIBLE` ; mode manuel : `IDENTITE_MANUELLE`. Le formulaire s'ouvre alors quand même, champs
  du permis vides = inchangés, et le dit.
- Dossier d'inscription : le numéro de permis vient de la lecture chiffrée existante (`/prospects/{id}/identite`,
  déjà tracée), faite à l'ouverture du formulaire si elle ne l'a pas été.
- Le numéro de permis prérempli n'est renvoyé que s'il change (comme les autres champs).
- Chaque formulaire de modification montre un encadré « Non modifiable ici » (cadenas, texte grisé, aucun champ de
  saisie) avec, le cas échéant, l'endroit où l'information se change : chauffeur — identifiant Yango, statut Yango
  (Control room), niveau (calcul mensuel), véhicule (« Changer de véhicule »), pays du permis ; véhicule —
  identifiant Yango, indicatif (Control room), chauffeurs liés (« Affecter un véhicule »).

## Conséquences
- Une ouverture du formulaire chauffeur coûte un appel Yango ; rien n'est mis en cache côté application.
- Le prospecteur ne voit pas le numéro de permis en clair : son formulaire reste « vide = inchangé ».
