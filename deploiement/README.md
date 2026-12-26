# Mise en service sur le VPS (`tmk.camdvr.org`)

Procédure propre au VPS qui héberge déjà VTC Manager et Immobilier Manager. L'infrastructure commune y est décrite
par `/opt/docker-compose.yml` (réseau `opt_infra_net`) : PostgreSQL `timescaledb`, Keycloak servi sous `/keycloak`,
MinIO, Nginx (`/opt/nginx/conf.d`, certificats `/etc/letsencrypt`). Partenaire n'y ajoute que deux conteneurs,
`partenaire-backend` et `partenaire-backoffice`, dont les images publiques sont poussées sur GHCR par `.github/workflows/backend-docker.yml` et
`backoffice-docker.yml` (ADR 0028).

Les étapes 1 à 6 se font **une seule fois**. Ensuite, chaque fusion dans `main` publie de nouvelles images, que
le VPS prend par l'étape 6.

## 1. Prérequis de l'infrastructure commune

> ⚠️ **Keycloak** : la connexion des chauffeurs et des prospecteurs par numéro passe par un échange de jetons
> (`KeycloakAuthAdapter`). Le service `keycloak` de `/opt/docker-compose.yml` doit avoir les options
> `token-exchange` et `admin-fine-grained-authz` ; sa commande actuelle (`start`) n'en active aucune. Ajouter à
> son `environment` :
>
> ```yaml
>       KC_FEATURES: token-exchange,admin-fine-grained-authz
> ```
>
> puis `cd /opt && docker compose up -d keycloak`. Keycloak redémarre (coupure de quelques secondes pour VTC
> Manager), sans effet sur ses données. Si VTC Manager utilise déjà la connexion par code, vérifier d'abord que
> ces options ne sont pas posées autrement (`docker inspect keycloak | grep -i features`).

- **DNS** : `partenaire.tmk.camdvr.org` → IP du VPS.
- **Certificat** : ajouter `partenaire.tmk.camdvr.org` au certificat `tmk.camdvr.org`, sauf s'il est générique.

## 2. Dossier et fichiers de Partenaire

```bash
mkdir -p /opt/tmk-partenaire/sauvegardes && cd /opt/tmk-partenaire
# depuis le poste : scp .env.example deploiement/init-partenaire.sql root@<vps>:/opt/tmk-partenaire/ && scp -r deploiement/keycloak root@<vps>:/opt/tmk-partenaire/
cp .env.example .env && chmod 600 .env
```

Renseigner `.env` (toutes les variables : le compose n'a aucune valeur par défaut). Valeurs propres au VPS :

| Variable | Valeur |
| --- | --- |
| `INFRA_NETWORK` | `opt_infra_net` |
| `DB_URL` | `jdbc:postgresql://timescaledb:5432/partenaire` |
| `DB_PASSWORD` | `openssl rand -base64 32` |
| `KEYCLOAK_AUTH_SERVER_URL` | `http://keycloak:8080/keycloak` |
| `KEYCLOAK_REALM` | `partenaire` (ADR 0040) |
| `KEYCLOAK_ISSUER_URI` | l'« issuer » relevé après l'étape 4 (commande : `bascule-realm/README.md`, A.2) ; il peut différer de l'adresse appelée |
| `KEYCLOAK_JWK_SET_URI` | `http://keycloak:8080/keycloak/realms/partenaire/protocol/openid-connect/certs` |
| `KEYCLOAK_CLIENT_SECRET`, `KEYCLOAK_ADMIN_CLIENT_SECRET` | `openssl rand -hex 32` chacun (posés dans Keycloak par l'étape 4) |
| `MINIO_ENDPOINT` | `http://minio:9000` ; compte dédié de préférence (le bucket `partenaire-documents` est créé au démarrage) |
| `PROSPECTION_CLE_CHIFFREMENT`, `PROSPECTION_CLE_EMPREINTE` | 32 caractères ou plus, **gardés aussi hors du serveur** |

## 3. Base de données

```bash
cd /opt/tmk-partenaire
docker exec -i timescaledb psql -U <POSTGRES_USER de /opt/.env> -d postgres \
  -v mdp="'<DB_PASSWORD du .env>'" < init-partenaire.sql
```

Les tables sont créées par Flyway au premier démarrage du backend.

## 4. Realm et clients Keycloak

> Partenaire tourne déjà sur le realm `vtc-manager` ? Suivre `bascule-realm/README.md`, pas cette étape.

```bash
cd /opt/tmk-partenaire && set -a && . ./.env && set +a      # secrets des clients, lus dans .env
read -p "Admin Keycloak : " KC_ADMIN && read -s -p "Mot de passe : " KC_ADMIN_PASSWORD && echo && export KC_ADMIN KC_ADMIN_PASSWORD
docker run --rm -v /opt/tmk-partenaire/keycloak:/k:ro --network opt_infra_net \
  -e REALM=partenaire -e KC_URL=http://keycloak:8080/keycloak -e SSL_REQUIS=none \
  -e KC_ADMIN -e KC_ADMIN_PASSWORD -e KEYCLOAK_CLIENT_SECRET -e KEYCLOAK_ADMIN_CLIENT_SECRET \
  alpine:3.20 sh /k/creer-realm.sh
```

`SSL_REQUIS=none`, comme `vtc-manager` : Nginx termine le HTTPS et ce Keycloak ne le sait pas. Avec `external`,
il répond « HTTPS required » à toute adresse publique, liens de réinitialisation du mot de passe compris.

Rejouable, sans effet sur le realm de VTC Manager. Créer ensuite les comptes de gestion et régler le serveur de
courriel : `bascule-realm/README.md`, A.3 et A.4.

## 5. Nginx

```bash
# depuis le poste : scp deploiement/nginx-partenaire.conf root@<vps>:/opt/nginx/conf.d/partenaire.conf
```

Ajouter `partenaire.tmk.camdvr.org` au `server_name` du bloc `listen 80`, puis :

```bash
docker exec nginx nginx -t && docker exec nginx nginx -s reload
```

## 6. Démarrage et mises à jour

Les images sont publiques (comme celles de VTC Manager) : aucune connexion à ghcr.io n'est nécessaire.

```bash
# depuis le poste, à chaque changement du compose : scp compose.prod.yml root@<vps>:/opt/tmk-partenaire/docker-compose-prod.yaml
cd /opt/tmk-partenaire
docker compose -f docker-compose-prod.yaml --env-file .env pull
docker compose -f docker-compose-prod.yaml --env-file .env up -d
```

Une variable du `.env` changée ne compte qu'après `up -d --force-recreate` (`docker restart` garde les anciennes).
Revenir à une version : `BACKEND_IMAGE=ghcr.io/koneaboud/yango-partenaire-backend:<commit court>` devant `up -d`
(de même `BACKOFFICE_IMAGE`).

## Vérifications

```bash
curl -s https://partenaire.tmk.camdvr.org/actuator/health                                  # {"status":"UP"}
curl -s -o /dev/null -w '%{http_code}\n' https://partenaire.tmk.camdvr.org/api/v1/niveaux       # 401
curl -s -o /dev/null -w '%{http_code}\n' https://partenaire.tmk.camdvr.org/backoffice/          # 200
docker logs partenaire-backend 2>&1 | grep -c '"level":"ERROR"'                                 # 0
```

## Sauvegarde

Avant chaque mise à jour importante, et chaque nuit (`crontab -e`) :

```bash
0 3 * * * docker exec timescaledb pg_dump -U partenaire -Fc partenaire > /opt/tmk-partenaire/sauvegardes/partenaire-$(date +\%F).dump && find /opt/tmk-partenaire/sauvegardes -name '*.dump' -mtime +14 -delete
```

Restauration : `docker exec -i timescaledb pg_restore -U partenaire -d partenaire --clean < <fichier>.dump`.
Les clés `PROSPECTION_CLE_*` sont indispensables pour relire les dossiers restaurés.
