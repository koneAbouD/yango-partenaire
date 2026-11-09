# ADR 0009 — Application Flutter : une base de code, deux cibles

- Statut : accepté — 9 novembre 2026 (lot 1)

## Décisions
- Un seul projet `mobile/app` avec deux points d'entrée : `lib/main.dart` (mobile : espace chauffeur et
  espace gestion selon le rôle, client Keycloak `partenaire-mobile`, connexion téléphone + SMS) et
  `lib/main_backoffice.dart` (Flutter Web, client `partenaire-backoffice`, espace gestion uniquement).
- OIDC avec PKCE via le paquet `oidc` (Android, iOS et Web). Rôles et téléphone lus dans le jeton d'accès ;
  le backend reste seul juge des droits.
- État : Riverpod ; navigation : go_router (redirections selon la session et le rôle).
- `mobile/packages/api_client` : client Dio typé **écrit à la main** et aligné sur `docs/openapi.json`
  (exporté par le test `OpenApiExportIT`). La génération automatique (openapi-generator + build_runner) est
  écartée au lot 1 : elle ajoutait une chaîne de génération lourde pour une API encore réduite. À reconsidérer
  quand l'API grossira (lots 2–3).
- Les versions des paquets sont celles compatibles avec Flutter 3.41 (Riverpod 2.6, go_router 17, oidc 4).
- Mode hors ligne : réservé aux inscriptions des prospecteurs (lot 2).
