# Application mobile et back-office (Flutter)

Une base de code, quatre cibles (ADR 0009, ADR 0039) :

| Cible | Point d'entrée | Connexion (par le backend, ADR 0013) | Contenu |
| --- | --- | --- | --- |
| Android « Partenaire TMK » | `lib/main_chauffeur.dart`, `--flavor chauffeur` | Téléphone, puis code d'accès et biométrie (`packages/tmk_pin`) | Espace chauffeur, notifications push |
| Android « TMK Prospecteur » | `lib/main_prospecteur.dart`, `--flavor prospecteur` | Idem | Espace prospecteur |
| Complète (iOS, développement) | `lib/main.dart` | Idem | Espaces chauffeur, prospecteur et gestion |
| Back-office Web | `lib/main_backoffice.dart` | Identifiant + mot de passe | Avances, recouvrement, chauffeurs, alertes, tableau de bord, intégration Yango, fidélité |

Organisation hexagonale (ADR 0010), comme VTC Manager :

```
lib/
  core/            config, error (Failure, ApiException), network (ApiClient), providers, theme, utils, widgets
  features/<f>/    data/{datasources,models,repositories_impl}, domain/{entities,repositories},
                   presentation/{providers,pages,widgets}
  screens/gestion/ coquille de navigation du back-office
  cibles/          une cible par application, un espace (routes) par public, routeur commun
  app.dart         application d'une cible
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
cd mobile/app && flutter run --flavor chauffeur -t lib/main_chauffeur.dart  # émulateur Android, backend local sur 8084
cd mobile/app && flutter run -t lib/main.dart                               # simulateur iOS (application complète)
cd mobile/app && PUBLIC=prospecteur ./run_device.sh                         # vrai téléphone (chauffeur par défaut)
cd mobile/app && flutter run -d chrome -t lib/main_backoffice.dart \
  --dart-define=API_URL=http://localhost:8084/api/v1                       # back-office en local
```

Adresse de l'API mobile, comme VTC Manager (`core/config/app_config.dart`) : `--dart-define=API_URL=…` (adresse
complète) l'emporte sur `--dart-define=DEV_HOST=<hôte>` (backend de développement sur 8084) ; sans l'un ni l'autre,
`10.0.2.2` (émulateur Android) ou `localhost` en debug, et refus de démarrer en release. HTTP en clair autorisé
seulement en debug/profile (manifestes Android). iPhone sur le Wi-Fi : le backend lancé depuis l'IDE écoute déjà sur toutes les interfaces. Configurations VS Code dans `.vscode/launch.json`.
Back-office dans Chrome : le profil `dev` du backend autorise les origines `localhost` (`app.cors.origines-autorisees`) ;
ailleurs, aucune origine tierce par défaut (`CORS_ORIGINES_AUTORISEES`).

Avec Docker Compose, le back-office est servi sur `http://localhost/backoffice/` (même origine que l'API).
L'application ne parle qu'au backend (`/api/v1/auth`), jamais à Keycloak. Biométrie : `NSFaceIDUsageDescription`
(iOS), `USE_BIOMETRIC` et `FlutterFragmentActivity` (Android).

## APK légers à distribuer directement (ADR 0039)

```bash
cd mobile/app && API_URL=https://<domaine>/api/v1 ./construire_apk.sh   # résultat : build/apk/<version>/
```

- `arm64` pour les téléphones récents, `arm32` pour les anciens ou l'entrée de gamme (il s'installe aussi sur la plupart
  des récents : à envoyer en cas de doute).
- Ne plus distribuer d'APK universel : son `versionCode` est plus bas que celui des APK par processeur, Android
  refuserait la mise à jour.

## Publication Google Play (ADR 0035)

```bash
cp mobile/app/android/key.properties.example mobile/app/android/key.properties   # une fois, puis le remplir
cd mobile/app && API_URL=https://<domaine>/api/v1 ./construire_aab.sh chauffeur     # puis prospecteur
```

- Clé d'upload hors dépôt (`key.properties` et `*.jks` ignorés), sauvegardée avec ses mots de passe ; Play App
  Signing garde la clé de signature finale.
- Avant chaque envoi : augmenter le `+N` de `version:` (`pubspec.yaml`). Conserver `build/symboles/<version>-<public>`.
- Parcours : test interne → test fermé → production en déploiement progressif. `ci.tmk.partenaire` (chauffeur) et
  `ci.tmk.partenaire.prospecteur` sont définitifs.

## Reste à faire
- Push FCM : `firebase_messaging` + `POST /notifications/appareils` (le backend stocke déjà les jetons).
- Mobile money (lot 4) ; chiffrement applicatif des photos en attente d'envoi sur le téléphone (aujourd'hui
  protégées par le seul bac à sable de l'application).
