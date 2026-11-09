# Application mobile et back-office (Flutter)

Réservé au **lot 1** (cahier des charges, section 12). Structure prévue (section 13) :

- `app/` : application Flutter (Riverpod, go_router, dio, freezed), espaces par rôle, stockage local chiffré
  pour les inscriptions hors ligne ;
- `backoffice/` : cible Flutter Web ;
- `packages/api_client/` : client généré depuis l'OpenAPI du backend (`docs/openapi.json`).

Authentification : Keycloak, client `partenaire-mobile` (PKCE, flux « téléphone + code SMS ») et
`partenaire-backoffice` (PKCE, identifiant + mot de passe).
