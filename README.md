# Application Partenaire Yango

Suivi des avances de recharge chauffeurs, fidélisation et rémunération des prospecteurs pour un partenaire de
flotte Yango en Côte d'Ivoire, intégrée à la Yango Fleet API.

- Cahier des charges : [docs/cahier_des_charges_v2.md](docs/cahier_des_charges_v2.md)
- Guide de développement : [CLAUDE.md](CLAUDE.md)
- Décisions d'architecture : [docs/adr/](docs/adr/)

## Démarrage rapide

```bash
cd infra
cp .env.example .env        # renseigner les mots de passe
docker compose --profile dev up -d --build
```

Le profil `dev` démarre un simulateur de la Fleet API (WireMock). Pour brancher le vrai parc, renseigner
`YANGO_BASE_URL=https://fleet-api.yango.tech`, `YANGO_CLIENT_ID`, `YANGO_API_KEY`, `YANGO_PARK_ID` dans `infra/.env`.

## Premiers pas après le démarrage

1. Console Keycloak `http://localhost:8180` : créer les comptes administrateur et gestionnaires dans le realm
   `partenaire`, leur attribuer les rôles. Les chauffeurs se connectent par téléphone (attribut `telephone`,
   format `+225XXXXXXXXXX`) ; en développement, le code SMS est écrit dans les logs Keycloak.
2. `POST /api/v1/yango/sync/REGLES_TRAVAIL`, `CATEGORIES` puis `CHAUFFEURS?complete=true` (rôle ADMIN).
3. `PUT /api/v1/yango/categories/{id}/usage` pour marquer la ou les catégories `COMMISSION_PARC`.
