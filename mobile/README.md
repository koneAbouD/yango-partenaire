# Application mobile et back-office (Flutter)

Une base de code, deux cibles (ADR 0009) :

| Cible | Point d'entrée | Connexion (par le backend, ADR 0013) | Contenu |
| --- | --- | --- | --- |
| Mobile (Android, iOS) | `lib/main.dart` | Téléphone + code WhatsApp, ou identifiant + mot de passe ; puis code d'accès et biométrie (`packages/tmk_pin`) | Espace chauffeur ; espace prospecteur ; espace gestion pour les gestionnaires |
| Back-office Web | `lib/main_backoffice.dart` | Identifiant + mot de passe | Avances, recouvrement, chauffeurs, alertes, tableau de bord, intégration Yango, fidélité |

Organisation hexagonale (ADR 0010), comme VTC Manager :

```
lib/
  core/            config, error (Failure, ApiException), network (ApiClient), providers, theme, utils, widgets
  features/<f>/    data/{datasources,models,repositories_impl}, domain/{entities,repositories},
                   presentation/{providers,pages,widgets}
  screens/gestion/ coquille de navigation du back-office
  app.dart         routes et redirections par rôle
```

Fonctionnalités : `auth`, `situation`, `avance`, `remboursement`, `chauffeur`, `recouvrement`, `notification`,
`integration_yango`, `prospection`. Les repositories renvoient `Either<Failure, T>` (fpdart).

### Espace prospecteur (lot 2)
- Saisie hors ligne : le dossier est un `Brouillon` (identifiant généré sur le téléphone) conservé dans le
  stockage sécurisé du système ; les photos, prises **uniquement à l'appareil photo** et géolocalisées, restent
  dans le répertoire privé de l'application jusqu'à leur envoi.
- `EnvoyerBrouillonsUseCase` envoie le dossier (idempotent) puis chaque photo, et reprend après une coupure.
- Permissions : caméra et localisation (`AndroidManifest.xml`, `Info.plist`).

## Commandes

```bash
cd mobile/app && flutter analyze && flutter test
cd mobile/packages/tmk_pin && flutter test                                  # code d'accès
cd mobile/app && flutter run -t lib/main.dart                               # backend local sur 8082
cd mobile/app && flutter run -d chrome -t lib/main_backoffice.dart \
  --dart-define=API_URL=http://localhost:8082/api/v1                       # back-office en local
```

Avec Docker Compose, le back-office est servi sur `http://localhost/backoffice/` (même origine que l'API).
L'application ne parle qu'au backend (`/api/v1/auth`), jamais à Keycloak. Biométrie : `NSFaceIDUsageDescription`
(iOS), `USE_BIOMETRIC` et `FlutterFragmentActivity` (Android).

## Reste à faire
- Push FCM : `firebase_messaging` + `POST /notifications/appareils` (le backend stocke déjà les jetons).
- Mobile money (lot 4) ; chiffrement applicatif des photos en attente d'envoi sur le téléphone (aujourd'hui
  protégées par le seul bac à sable de l'application).
