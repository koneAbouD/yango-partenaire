# ADR 0037 — Changement de numéro d'un chauffeur, vérifié par téléphone

- Statut : accepté — 25 décembre 2026. Complète les ADR 0015, 0017, 0026 et 0029 ; remplace la modification directe
  du téléphone par la gestion (ADR 0026).

## Contexte
Le numéro est l'identité du chauffeur : il ouvre l'application, et c'est lui que connaît Yango. Celui qui fait
changer le numéro d'un compte prend le compte. Aucun SMS ni message WhatsApp n'est envoyé : la preuve que le
nouveau numéro appartient au chauffeur ne peut venir que d'un appel.

## Décisions

### Demande
- Accueil de l'application → « Changer de numéro » : nouveau numéro saisi deux fois, sans redemander le code d'accès.
  L'application joint le jeton de la session d'appareil (ADR 0029), que le serveur vérifie sans le faire tourner : la
  demande vient du téléphone autorisé du chauffeur, un jeton d'accès seul ne suffit pas.
- Refusés : numéro déjà porté par un chauffeur, un prospecteur ou une demande ouverte ; seconde demande. Aucun délai
  entre deux changements : l'administrateur voit la date du précédent et juge.
- Plafonds : 5 demandes par jour, annulées comprises, et 10 essais par quart d'heure, aboutis ou non ; sinon un
  chauffeur pourrait chercher quels numéros sont inscrits, ou noyer les administrateurs d'alertes.
- La demande est signalée sur l'accueil et s'annule tant qu'elle n'est pas en cours d'acceptation. Elle expire après
  24 h.
- Un gestionnaire ou un administrateur crée la demande, depuis la fiche, d'un chauffeur sans
  accès à l'application ; la vérification reste due. Un gestionnaire ne peut ni l'accepter ni la refuser.

### Vérification (`ADMIN` seulement ; ni gestionnaire, ni superviseur, ni prospecteur)
1. Appel à l'ancien numéro : confirmé, ou injoignable. Injoignable : permis et date de naissance contrôlés, motif.
2. Le chauffeur rappelle depuis le nouveau numéro et le dicte. L'administrateur le saisit **sans voir celui de la
   demande** ; le serveur compare. Cinq écarts refusent la demande.
3. Chauffeur toujours actif et numéro toujours libre sont revérifiés à l'acceptation.

### Changement
- Yango Fleet d'abord, hors transaction, puis la base. Un arrêt entre les deux se reprend en acceptant à nouveau.
- Sessions, téléphones autorisés et connexions en attente des deux numéros sont fermés ; seul le téléphone du
  chauffeur, si sa session y était ouverte, reste autorisé sous le nouveau numéro. L'écran de connexion explique
  pourquoi (401 `NUMERO_CHANGE`), et un nouveau code d'accès est choisi.
- **Numéros réattribués.** Le compte Keycloak ne connaît que le numéro. `numero_ferme` date le dernier changement de
  titulaire de chaque numéro : tout jeton émis avant, d'accès (`VerificationCompteMobile`) ou de rafraîchissement, est
  refusé. L'ancien titulaire d'un numéro n'entre donc pas dans le compte du nouveau.
- Traitée ailleurs pendant l'appel à Yango, une acceptation n'écrit rien ici.
- Le compte prospecteur du chauffeur suit le nouveau numéro. Le compte VTC Manager n'est pas modifié.
- Les recharges restent possibles aussitôt : pas de délai après un changement. Audit avec numéros masqués ; notifications dans l'application seulement.
- Refus annoncé dans l'application sur toutes les pages, une fois, avec son motif : la demande est relue à la réception d'une notification, au retour dans l'application, et toutes les 20 s tant qu'elle est ouverte.
- Un numéro changé au Control room, ou corrigé par le prospecteur, ferme de même les accès des deux numéros.

### Fermé par la même occasion
- « Modifier le chauffeur » ne propose plus le téléphone à la gestion une fois le profil créé
  (`TELEPHONE_PAR_DEMANDE`). La correction du prospecteur dans son délai est conservée.
- La connexion par code WhatsApp, que l'application n'utilise plus (`auth.otp.active: false`) : elle contournerait
  l'autorisation du téléphone.
- La connexion des comptes mobiles par mot de passe, que l'application n'utilise pas, et les jetons de VTC Manager :
  seul un jeton issu de la connexion par numéro (client `partenaire-admin`) ouvre un compte mobile
  (`CONNEXION_PAR_NUMERO`). Un mot de passe contournait la validation du téléphone et survivait au changement. Le choix
  d'un mot de passe est réservé à la gestion.

Délais et plafonds : `changement-numero` dans `application.yml`.

## Conséquences et limites
- La sécurité repose sur le sérieux des deux appels. L'identifiant affiché par un téléphone peut être falsifié :
  c'est le chauffeur qui rappelle, et dans le doute l'administrateur rappelle lui-même le nouveau numéro.
- L'effet du changement de téléphone par la Fleet API sur la connexion à Yango Pro n'est pas documenté : à essayer
  avec un chauffeur volontaire avant l'ouverture à tous.
- Un administrateur peut créer une demande et l'accepter seul : le chauffeur en est averti dans l'application, et
  l'audit garde son nom.
- Un téléphone laissé déverrouillé suffit à créer une demande : le chauffeur en est averti et peut l'annuler, et les
  deux appels de l'administrateur restent la barrière.
- Un numéro refusé ici après l'écriture chez Yango y reste changé ; la synchronisation le reprend, accès fermés.
- Une synchronisation lancée pendant l'acceptation peut remettre brièvement l'ancien numéro ; la suivante corrige.
- Sans délai sur les recharges, un compte détourné pourrait en demander une avant que le chauffeur se manifeste : la
  vérification par l'administrateur est la seule barrière.
