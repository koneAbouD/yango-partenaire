# ADR 0013 — Authentification par le backend, dans le Keycloak de VTC Manager

- Statut : accepté — 13 novembre 2026. Partage du realm remplacé par l'ADR 0040. Remplace la connexion OIDC (redirection Keycloak, code SMS par un
  module Keycloak) de l'ADR 0009 et du lot 0.

## Contexte
Partenaire doit se connecter comme VTC Manager, et dans le même Keycloak et le même realm (`vtc-manager`),
avec ses propres clients. Un chauffeur peut utiliser les deux applications.

## Décisions

### Le backend est le seul à parler à Keycloak
- Les applications (mobile et back-office) n'appellent que `/api/v1/auth` : connexion par identifiant et mot de
  passe, demande et vérification d'un code OTP, rafraîchissement, déconnexion, choix d'un mot de passe, mot de
  passe oublié. Elles ne contiennent ni adresse de Keycloak ni secret.
- Client confidentiel **`partenaire-backend`** : connexion par mot de passe (grant `password`, scope
  `offline_access` pour une session hors ligne), rafraîchissement, déconnexion.
- Compte de service **`partenaire-admin`** : création des comptes, attribution des rôles, et émission de jetons
  après un code OTP vérifié par **échange de jetons** (impersonation, vers `partenaire-backend`). Le mot de
  passe éventuel du compte n'est jamais touché : connexion par code et par mot de passe coexistent.
- Keycloak refuse qu'un autre client rafraîchisse ou révoque un jeton : le backend choisit le client d'après le
  claim `azp` du jeton de rafraîchissement.
- Keycloak 26 ne sait pas rafraîchir un jeton d'échange demandé hors ligne (« Session doesn't have required
  client ») : l'échange se fait sans `offline_access`. La session suit alors les délais du realm.
  Sur mobile, le code rouvre donc la session par un jeton d'appareil propre au backend (ADR 0029).
  Pour la même raison, l'échange ne précise pas d'`audience` (sinon le jeton de rafraîchissement est refusé) :
  le jeton porte quand même les rôles et l'audience `partenaire-backend`.
- Keycloak 26.8 n'accepte sur son API d'administration que les jetons portant le scope `kc-admin-api` : il est
  ajouté au compte de service quand il existe.

### Realm partagé avec VTC Manager
- Les rôles de Partenaire (ADMIN, GESTIONNAIRE, SUPERVISEUR, CHAUFFEUR, PROSPECTEUR) sont des **rôles du client
  `partenaire-backend`** (`resource_access.partenaire-backend.roles`), pas du realm. Un administrateur VTC n'a
  aucun droit dans Partenaire, et inversement.
- Comptes des chauffeurs et prospecteurs au format de VTC Manager :
  - nom d'utilisateur `225XXXXXXXXXX` (indicatif sans « + ») ;
  - courriel synthétique `<nom>@chauffeur.tmk.local`, vérifié ;
  - aucune action requise (sans courriel, Keycloak refuse la connexion).

  Un compte VTC existant est repris tel quel ; Partenaire n'y ajoute que ses rôles.
- Le profil utilisateur du realm ne déclare pas d'attribut `telephone` : le backend retrouve le numéro du
  chauffeur dans le claim `telephone` s'il existe, sinon dans le nom d'utilisateur (`ChauffeurConnecte`).
- `~/Projets/Infrastructures/partenaire/keycloak/configurer.sh` (appelé par `creer-realm.sh`, rejouable) crée les clients, leurs rôles
  et les permissions fines. Il **ajoute** la politique « client partenaire-admin » aux permissions
  d'impersonation et d'échange de jetons (stratégie AFFIRMATIVE), sans retirer celle de VTC Manager.
- Le Keycloak, sa base et sa sauvegarde appartiennent à l'infrastructure de VTC Manager. Le Compose de
  Partenaire n'en démarre plus. En local, le backend Partenaire passe sur le port 8084 (8080 : Keycloak de VTC,
  8081 : son backend, 8082-8083 : Immobilier Manager).

### Codes OTP (chauffeurs et prospecteurs)
- 6 chiffres, valables 5 minutes, 5 envois par heure et par numéro, 5 essais. Seule l'empreinte BCrypt est
  conservée (`code_otp`).
- Un essai manqué est enregistré avant l'erreur, dans sa propre transaction : sans cela, l'annulation de la
  transaction effaçait le décompte et les essais devenaient illimités.
- Réponse identique que le numéro ait un compte ou non. Le plafond d'envois s'applique dans les deux cas.
- Ont droit au code : un chauffeur actif du parc non licencié chez Yango, ou un prospecteur actif.
- Envoi par WhatsApp Cloud API, avec un modèle *Authentication* comme VTC Manager. Désactivé, le code est
  écrit dans les logs (développement).

### Mobile : code d'accès et biométrie (paquet `tmk_pin` de VTC Manager)
- Après la connexion, un code à 5 chiffres est obligatoire (l'ADR 0015 retire le code WhatsApp de la connexion
  des chauffeurs et prospecteurs). Le jeton de rafraîchissement n'est conservé sur
  l'appareil que chiffré par une clé dérivée du code (PBKDF2 + AES-GCM). Face ID ou l'empreinte sont
  facultatifs.
- Biométrie (comme Immobilier Manager) : proposée une seule fois, à l'accueil qui suit le code (choix, reprise
  ou déverrouillage), refus compris ; l'écran de code lance ensuite l'invite système d'emblée. L'option se règle
  dans **Réglages** (`/reglages`), qui regroupe aussi le changement de code, le mot de passe, le verrouillage et
  la déconnexion — les accueils n'ont plus de bouton de déconnexion.
- Verrouillage :
  - après 15 minutes d'inactivité ;
  - quand l'utilisateur revient après plus de 2 minutes hors de l'application (ADR 0029), ou plus de 10 minutes
    pour une sortie voulue (appareil photo des dossiers, invite biométrique) ;
  - au démarrage de l'application.
- Le back-office web n'a pas de code d'accès : la session reprend tant que le jeton de rafraîchissement est
  valable.
