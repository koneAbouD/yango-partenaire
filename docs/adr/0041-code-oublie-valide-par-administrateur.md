# ADR 0041 — Code d'accès oublié, validé par un administrateur

- Statut : accepté — 26 décembre 2026. Complète les ADR 0015, 0017 et 0029.

## Contexte
Chauffeurs et prospecteurs n'ont pas de mot de passe : ils ont un code d'accès propre à leur téléphone. « Code oublié »
l'effaçait, puis la connexion par numéro s'ouvrait aussitôt, le téléphone étant déjà autorisé. Qui tenait le téléphone
et connaissait le numéro choisissait donc un nouveau code, sans que personne ne le sache.

## Décisions
- « Code oublié ? », au verrouillage comme à la reprise du code, envoie aussitôt la demande, sans redemander le
  numéro (celui du compte auquel le code est rattaché), puis efface le code et ferme la session. L'écran d'attente est
  celui de la validation d'un téléphone. Un **administrateur** doit accepter ; l'application passe alors d'elle-même au
  choix du nouveau code. Refusée ou expirée, la demande se renvoie depuis cet écran.
- Cinq codes faux : la demande part d'elle-même, sinon il suffirait de se tromper cinq fois.
- Sans réseau, rien n'est effacé : le code peut encore servir. Le numéro n'est ressaisi que si le téléphone ne le
  connaît pas, si le serveur ne le reconnaît plus, ou si l'utilisateur choisit d'en utiliser un autre.
- `POST /api/v1/auth` avec `codeOublie: true` : le téléphone n'est plus autorisé pour ce numéro, et une demande
  (motif `CODE_OUBLIE`) est toujours créée. Même suivi et même durée que l'ADR 0017 (15 minutes).
- `ADMIN` seulement. Le prospecteur, le superviseur et le gestionnaire ne voient pas la demande et ne peuvent pas la
  décider (404), à la différence d'un nouveau téléphone.
- Back-office, page « Connexions » : la demande est marquée « Code oublié », et la confirmation demande d'appeler la
  personne. Alerte `CODE_OUBLIE_A_VALIDER`. Le motif est gardé dans l'audit.
- L'application retient que la validation est due jusqu'à ce qu'elle soit accordée, même fermée puis relancée : elle
  reprend alors le suivi de la même demande.
- Changer son code en connaissant l'actuel (Réglages) reste libre.

## Conséquences et limites
- Sans administrateur disponible, l'utilisateur reste bloqué : la demande expire et doit être refaite.
- Le code n'existe que sur le téléphone : le serveur ne sait pas qu'il a été oublié, c'est l'application qui le dit.
  Réinstaller l'application ou effacer ses données en fait un nouveau téléphone : la validation de l'ADR 0017
  s'applique alors, par le prospecteur, le superviseur ou la gestion, et non par le seul administrateur.
- Le serveur doit être déployé avant l'application : un serveur plus ancien ignore `codeOublie`.
