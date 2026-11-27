# ADR 0017 — Validation des nouveaux téléphones par un tiers

- Statut : accepté — 27 novembre 2026. Complète l'ADR 0015 : lève son risque accepté (connaître le numéro d'un
  chauffeur suffisait pour ouvrir son compte sur un nouveau téléphone).

## Contexte
La connexion par numéro (ADR 0015) n'avait aucun facteur de possession. Plutôt que le code WhatsApp, le métier veut
que la personne qui connaît le demandeur confirme la connexion : le prospecteur qui a inscrit le chauffeur.

## Décisions

### Quand
À la première connexion sur **chaque nouveau téléphone**. L'application tire au sort un identifiant d'appareil
(128 bits) à sa première ouverture et le garde dans le stockage sécurisé ; il survit à la déconnexion et à l'oubli
du code. Sur un téléphone déjà validé pour ce numéro (`appareil_connu`), la connexion est directe. Le déverrouillage
par code ou biométrie n'est pas concerné.

### Qui valide (`ValidationConnexionRepository.valideurProspecteur`)
1. Chauffeur inscrit par un prospecteur actif : **ce prospecteur**.
2. Prospecteur rattaché à un superviseur actif : **ce superviseur**.
3. Sinon (chauffeurs importés de Yango, prospecteurs sans superviseur) : **la gestion** (ADMIN, GESTIONNAIRE,
   SUPERVISEUR), alertée au back-office (`CONNEXION_A_VALIDER`).

La gestion voit aussi les demandes adressées aux prospecteurs et peut les traiter si l'un d'eux ne répond pas.

### Déroulé
1. `POST /api/v1/auth` (`telephone`, `appareilId`, `appareil`) : plafond de tentatives, éligibilité, puis
   - téléphone connu : 200 et les jetons ;
   - téléphone nouveau : 202 et une demande (`demande_connexion`), avec le valideur et un **jeton de suivi** de
     256 bits remis à ce seul téléphone (seule son empreinte SHA-256 est conservée).
2. Le téléphone interroge `POST /api/v1/auth/demandes/{id}/suivi` (toutes les 4 s) avec son jeton :
   202 tant qu'elle attend ; 200 et les jetons une fois acceptée — **une seule fois** (statut `UTILISEE`), et le
   téléphone devient connu ; 401 si refusée, expirée ou si le jeton ne correspond pas.
3. Le valideur décide : `/api/v1/prospecteurs/me/demandes-connexion/{id}/acceptation|refus` (prospecteur
   désigné seulement), `/api/v1/demandes-connexion/{id}/acceptation|refus` (gestion). Décision tracée dans
   l'audit.
4. Une demande expire après `auth.connexion.duree-validation` (15 min). Une nouvelle demande du même téléphone
   remplace la précédente.

### Application
- Écran d'attente : qui doit valider, compte à rebours, rappel de prévenir le valideur ; refus ou expiration
  expliqués.
- Prospecteur : bandeau « N connexions à valider » sur l'accueil et page dédiée (rafraîchie toutes les 15 s), avec
  confirmation qui rappelle de ne valider qu'une demande attendue.
- Back-office : entrée « Connexions ».

## Conséquences
- À la mise en service, chaque utilisateur repasse une fois par la validation sur son téléphone actuel (aucun
  appareil n'est encore connu).
- Le prospecteur n'est pas notifié par push : il voit le bandeau en ouvrant l'application (le demandeur est invité
  à le prévenir). Une notification push sera utile quand les notifications des prospecteurs existeront.
- Les routes OTP (`/auth/otp/*`) restent inutilisées.
- Le chauffeur est prévenu par notification push de chaque ouverture de session (ADR 0018).
