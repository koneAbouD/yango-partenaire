# ADR 0029 — Session d'appareil : le code d'accès rouvre la session sans dépendre de Keycloak

- Statut : accepté — 29 novembre 2026. Complète les ADR 0013 (code d'accès, verrouillage), 0015 et 0017
  (connexion par numéro, appareils validés).

## Contexte
Les chauffeurs et prospecteurs étaient déconnectés après un temps de connexion, alors que l'application mobile
devait seulement se verrouiller et redemander le code. Cause : la connexion par numéro émet ses jetons par un
**échange de jetons** que Keycloak 26 ne sait pas rendre hors ligne (ADR 0013). La session suit donc les délais du
realm `vtc-manager`, partagé avec VTC Manager (par défaut 30 minutes d'inactivité, 10 heures au plus). Pendant le
verrouillage, le jeton de rafraîchissement dort dans le coffre sans être rafraîchi : au déverrouillage, Keycloak
le refuse. Allonger les délais du realm toucherait VTC Manager ; un délai par client ne peut pas les dépasser.
De plus, une panne réseau au déverrouillage effaçait la session comme un refus.

## Décisions
- **Jeton d'appareil** émis par le backend après chaque connexion par numéro (`ouvrirSurAppareil`) : 256 bits
  aléatoires, lié à l'`appareilId` du téléphone (ADR 0017), dont seule l'empreinte SHA-256 est en base
  (`session_appareil`). Le coffre du code le garde (préfixe `appareil:`) à la place du jeton Keycloak ; une
  connexion par mot de passe (session hors ligne) garde, elle, son jeton de rafraîchissement.
- **Réouverture** `POST /api/v1/auth/appareil/reouverture` : le backend vérifie le jeton, le compte (chauffeur ou
  prospecteur toujours actif) et émet des jetons Keycloak neufs par l'échange de jetons, plus un nouveau jeton
  d'appareil. Keycloak est appelé hors transaction.
- **Rotation en deux temps**, tolérante aux réponses perdues : chaque réouverture pose un jeton *proposé* ; le jeton
  *courant* reste valable tant que le proposé n'a pas servi. Quand il sert, il devient courant et l'ancien est
  *retiré*. Présenter un jeton retiré trahit une copie : la session est révoquée (le téléphone légitime aussi
  devra se reconnecter). Seul le dernier jeton retiré est conservé.
- **Expiration glissante** de 90 jours sans ouverture (`auth.connexion.duree-session-appareil`).
- **Un seul téléphone actif par numéro** : une nouvelle connexion ferme les sessions ouvertes.
- **Motifs de révocation** : `NOUVELLE_CONNEXION`, `DECONNEXION`, `GESTION`, `REUTILISATION`, `AUTRE_APPAREIL`,
  `EXPIREE`, `COMPTE_INACTIF`. Un compte désactivé est fermé à sa prochaine réouverture.
- **Back-office** : la fiche chauffeur liste les téléphones connectés et permet de les déconnecter
  (`GET /api/v1/sessions-appareil?telephone=`, `POST /api/v1/sessions-appareil/{id}/revocation`, ADMIN et
  GESTIONNAIRE).
- **Mobile** :
  - code juste mais serveur injoignable ou en erreur : la session reste sous clé, sans rien effacer, et l'écran
    invite à réessayer (`HorsLigne`) ; seul un refus du serveur (401) renvoie à la connexion ;
  - **délai de grâce de 2 minutes** en arrière-plan : un aller-retour vers l'application Yango Pro ne redemande
    pas le code. Compromis : pendant ce délai, l'aperçu du sélecteur d'applications montre les données. Les
    sorties voulues gardent leurs 10 minutes ; le démarrage et 15 minutes d'inactivité verrouillent toujours.

## Conséquences
- Une connexion complète n'est plus demandée qu'à la première installation, après une déconnexion, un code
  oublié ou cinq codes faux, une révocation, ou 90 jours sans ouvrir l'application.
- Limite : une déconnexion depuis l'écran verrouillé n'envoie pas le jeton d'appareil (il est dans le coffre,
  fermé) ; la session reste ouverte côté serveur jusqu'à la prochaine connexion, qui la ferme.
- La sécurité du jeton d'appareil repose sur le coffre (PBKDF2 + AES-GCM, ADR 0013) et la détection de copie.
