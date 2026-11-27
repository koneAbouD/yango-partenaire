# ADR 0018 — Alertes push du compte chauffeur, captures d'écran bloquées

- Statut : accepté — 27 novembre 2026. Complète les ADR 0016 (tout véhicule du parc se prend) et 0017 (validation
  des nouveaux téléphones).

## Contexte
Un chauffeur doit savoir vite qu'on agit sur son compte sans lui : ouverture de session, changement de véhicule.
Depuis l'ADR 0016, n'importe quel véhicule du parc peut être pris, même en service ou partagé : sans garde-fou, un
abus passe inaperçu. Enfin, montants, soldes et code de parrainage ne doivent pas sortir de l'application par une
capture d'écran ou par l'aperçu des applications récentes.

## Décisions

### Notifications push par Firebase, à l'image de VTC Manager
- Backend : `FcmEnvoyeur` (Firebase Admin SDK, FCM HTTP v1) remplace le journal pour le canal `PUSH` quand
  `notification.push.enabled` est vrai (`PUSH_ENABLED`). Clé du compte de service par `FCM_CREDENTIALS_B64` ou
  `FCM_CREDENTIALS_PATH`, **jamais versionnée ni journalisée**. Projet Firebase : `tmk-vtc`, partagé avec VTC Manager.
  Envois groupés par 500 ; jetons rejetés définitivement (`UNREGISTERED`, `INVALID_ARGUMENT`) retirés ; panne
  d'ensemble ⇒ nouvelle tentative par le job d'envoi. Le message porte `type = NOTIFICATION` et rien d'autre en
  données.
- Mobile : paquet `tmk_push` repris de VTC Manager (`mobile/packages/tmk_push`). Jeton déposé à l'ouverture d'une
  session chauffeur (`POST /notifications/appareils`), redéposé à chaque rotation, retiré à la déconnexion avant la
  révocation (`DELETE /notifications/appareils/{jeton}`). Une notification touchée ouvre la page des notifications,
  une fois l'application déverrouillée. Canal Android `vtc_notifications_default` (« Alertes Partenaire »).
- Sans `google-services.json` (console Firebase, application `ci.tmk.partenaire`), l'application se construit et
  fonctionne, sans notifications push. Les prospecteurs n'ont pas encore de notifications push.

### Alertes du compte (`AlertesCompteService`)
| Évènement | Destinataire | Gabarit |
| --- | --- | --- |
| Session ouverte par `POST /auth` (téléphone connu) ou par une demande acceptée (ADR 0017) | le chauffeur | `CONNEXION_NOUVELLE` |
| Véhicule changé dans l'application ou chez Yango (synchronisation) | le chauffeur | `VEHICULE_CHANGE`, `VEHICULE_RETIRE` |
| Véhicule pris alors qu'il est lié à d'autres chauffeurs | chacun de ces chauffeurs | `VEHICULE_PRIS` |
| Véhicule pris, en service chez Yango (`working`) sans autre chauffeur connu | la gestion (back-office) | `VEHICULE_PRIS_EN_SERVICE` |

- L'alerte de connexion part après l'ouverture effective de la session : un refus de Keycloak n'alerte personne.
  Le déverrouillage par code ou biométrie n'est pas une connexion.
- Les textes s'affichent sur l'écran verrouillé : plaque et prénom seulement, ni montant ni nom complet ; ils
  invitent à appeler le gestionnaire si ce n'est pas le chauffeur.

### Captures d'écran
`FLAG_SECURE` sur l'activité Android : ni capture ni enregistrement d'écran, aperçu vide dans les applications
récentes. iOS n'offre pas d'équivalent fiable ; non traité.

## Conséquences
- Mise en service : ajouter l'application Android `ci.tmk.partenaire` (et iOS plus tard) au projet Firebase
  `tmk-vtc`, déposer `google-services.json` dans `mobile/app/android/app/`, puis `PUSH_ENABLED=true` et la clé du
  compte de service côté backend.
- Le chauffeur reçoit aussi l'alerte de connexion sur le téléphone qui vient de se connecter, s'il y dépose son
  jeton avant l'envoi : sans gravité, le texte reste juste.
- L'assistance ne peut plus demander une capture d'écran de l'application Android.
