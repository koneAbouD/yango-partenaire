# Application mobile et back-office (Flutter)

Une base de code, deux cibles (ADR 0009) :

| Cible | Point d'entrée | Client Keycloak | Contenu |
| --- | --- | --- | --- |
| Mobile (Android, iOS) | `lib/main.dart` | `partenaire-mobile` (téléphone + code SMS) | Espace chauffeur ; espace gestion pour les gestionnaires |
| Back-office Web | `lib/main_backoffice.dart` | `partenaire-backoffice` | Avances, recouvrement, chauffeurs, alertes, tableau de bord, intégration Yango |

`packages/api_client` : client Dio typé de l'API `/api/v1` (aligné sur `docs/openapi.json`).

## Commandes

```bash
cd mobile/packages/api_client && dart test
cd mobile/app && flutter analyze && flutter test
cd mobile/app && flutter run -t lib/main.dart \
  --dart-define=API_URL=http://10.0.2.2:8080/api/v1 \
  --dart-define=OIDC_ISSUER=http://10.0.2.2:8180/realms/partenaire          # émulateur Android
cd mobile/app && flutter run -d chrome -t lib/main_backoffice.dart \
  --dart-define=API_URL=http://localhost:8080/api/v1                       # back-office en local
```

Avec Docker Compose, le back-office est servi sur `http://localhost/backoffice/` (même origine que l'API).
Retour OIDC mobile : `ci.tmk.partenaire:/oauth2redirect` (placeholder Android `oidcRedirectScheme`,
`CFBundleURLTypes` dans `ios/Runner/Info.plist`).

## Reste à faire
- Push FCM : `firebase_messaging` + `POST /notifications/appareils` (le backend stocke déjà les jetons).
- Mobile money (lot 4), espace prospecteur avec inscription hors ligne (lot 2).
