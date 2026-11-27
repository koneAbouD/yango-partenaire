# ADR 0015 — Connexion des chauffeurs et prospecteurs par numéro, code d'accès

- Statut : accepté — 27 novembre 2026. Modifie l'ADR 0013 (codes OTP et code d'accès mobile) pour l'application mobile.

## Contexte
Le parcours de connexion des chauffeurs et des prospecteurs doit être court : saisie du numéro, création d'un code, accueil ; puis,
aux ouvertures suivantes, saisie du seul code. Le code WhatsApp de l'ADR 0013 est retiré de ce parcours à la
demande du métier.

## Décisions

### Première connexion sur un appareil
1. Saisie du numéro de téléphone.
2. `POST /api/v1/auth` (`ConnecterParTelephoneUseCase`) vérifie que ce numéro est celui d'un **chauffeur actif
   du parc**, non licencié chez Yango, et/ou d'un **prospecteur actif** ; le compte reçoit les rôles trouvés :
   - d'abord dans la base (chauffeurs synchronisés depuis `driver-profiles/list`) ;
   - sinon chez Yango : `POST /v1/parks/driver-profiles/list` avec `query.text` = le numéro. La recherche texte
     étant large, seuls les profils dont un numéro correspond exactement sont importés
     (`SynchroniserChauffeursUseCase.importerParTelephone`), puis la vérification est refaite en base.
   - Numéro inconnu : `401 COMPTE_INCONNU` (le numéro n'est plus neutre : le parcours l'exige). Yango
     injoignable : `503`.
3. Les jetons sont émis comme après un code OTP (`OuvertureSessionMobileService` : compte Keycloak partagé avec
   VTC Manager, rôles du client Partenaire, échange de jetons).
4. Création du code d'accès à **5 chiffres** (comme VTC Manager et Immobilier Manager), puis confirmation, puis
   accueil.

### Ouvertures suivantes
Écran de saisie du code d'accès (ou biométrie), puis accueil — inchangé (paquet `tmk_pin`, coffre chiffré par une
clé dérivée du code).

### Code WhatsApp
L'application n'utilise plus `/auth/otp/*` (page de saisie du code retirée). Les routes restent côté backend,
prêtes à servir si le code WhatsApp est remis au premier appareil.

## Conséquences et risque accepté

> Révisé le 27 novembre 2026 : le risque ci-dessous est levé par l'ADR 0017 (validation de chaque nouveau
> téléphone par le prospecteur, le superviseur ou la gestion). Les tentatives sont aussi plafonnées par numéro et
> par adresse IP (`auth.connexion`, table `tentative_connexion`).

- **Sans facteur de possession, connaître le numéro d'un chauffeur ou d'un prospecteur suffit pour ouvrir son compte sur un nouvel
  appareil** (avances, remboursements, fidélité, commissions). Le risque a été présenté et accepté par le métier.
- Pistes pour le réduire si besoin : remettre le code WhatsApp au premier appareil seulement, plafonner les
  connexions par numéro et par adresse IP, notifier le chauffeur à chaque nouvel appareil, exiger une validation
  au back-office avant la première avance d'un appareil nouveau.
