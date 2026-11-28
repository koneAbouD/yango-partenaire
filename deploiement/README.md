# Mise en service sur le VPS (`tmk.camdvr.org`)

Procédure propre au VPS qui héberge déjà VTC Manager et Immobilier Manager. L'infrastructure commune y est décrite
par `/opt/docker-compose.yml` (réseau `opt_infra_net`) : PostgreSQL `timescaledb`, Keycloak servi sous `/keycloak`,
MinIO, Nginx (`/opt/nginx/conf.d`, certificats `/etc/letsencrypt`). Partenaire n'y ajoute que deux conteneurs,
`partenaire-backend` et `partenaire-backoffice`, déployés par `.github/workflows/deploiement.yml` (ADR 0027).

Les étapes 1 à 6 se font **une seule fois**. Ensuite, chaque fusion dans `main` déploie automatiquement.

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
# depuis le poste : scp .env.example deploiement/init-partenaire.sql deploiement/keycloak/configurer.sh root@<vps>:/opt/tmk-partenaire/
cp .env.example .env && chmod 600 .env
```

Renseigner `.env` (toutes les variables : le compose n'a aucune valeur par défaut). Valeurs propres au VPS :

| Variable | Valeur |
| --- | --- |
| `INFRA_NETWORK` | `opt_infra_net` |
| `DB_URL` | `jdbc:postgresql://timescaledb:5432/partenaire` |
| `DB_PASSWORD` | `openssl rand -base64 32` |
| `KEYCLOAK_AUTH_SERVER_URL` | `http://keycloak:8080/keycloak` |
| `KEYCLOAK_ISSUER_URI` | le même que VTC Manager : `grep ISSUER /opt/tmk-manager/.env` |
| `KEYCLOAK_JWK_SET_URI` | `http://keycloak:8080/keycloak/realms/vtc-manager/protocol/openid-connect/certs` |
| `MINIO_ENDPOINT` | `http://minio:9000` ; compte dédié de préférence (le bucket `partenaire-documents` est créé au démarrage) |
| `PROSPECTION_CLE_CHIFFREMENT`, `PROSPECTION_CLE_EMPREINTE` | 32 caractères ou plus, **gardés aussi hors du serveur** |

## 3. Base de données

```bash
cd /opt/tmk-partenaire
docker exec -i timescaledb psql -U <POSTGRES_USER de /opt/.env> -d postgres \
  -v mdp="'<DB_PASSWORD du .env>'" < init-partenaire.sql
```

Les tables sont créées par Flyway au premier démarrage du backend.

## 4. Clients Keycloak

```bash
docker run --rm -v /opt/tmk-partenaire/configurer.sh:/configurer.sh:ro --network opt_infra_net \
  -e REALM=vtc-manager -e KC_URL=http://keycloak:8080/keycloak \
  -e KC_ADMIN=… -e KC_ADMIN_PASSWORD=… \
  -e KEYCLOAK_CLIENT_SECRET=<du .env> -e KEYCLOAK_ADMIN_CLIENT_SECRET=<du .env> \
  alpine:3.20 sh /configurer.sh
```

Rejouable. Les permissions de VTC Manager sont conservées (la politique de Partenaire s'y ajoute).

## 5. Nginx

```bash
# depuis le poste : scp deploiement/nginx-partenaire.conf root@<vps>:/opt/nginx/conf.d/partenaire.conf
```

Ajouter `partenaire.tmk.camdvr.org` au `server_name` du bloc `listen 80`, puis :

```bash
docker exec nginx nginx -t && docker exec nginx nginx -s reload
```

## 6. GitHub

Environnement `production` (Settings → Environments), secrets :

| Secret | Valeur |
| --- | --- |
| `VPS_HOST` | IP ou nom du VPS |
| `VPS_USER` | utilisateur SSH qui peut lancer `docker` |
| `VPS_SSH_KEY` | clé privée **dédiée** au déploiement (sa clé publique dans `~/.ssh/authorized_keys` du VPS) |
| `VPS_KNOWN_HOSTS` | `ssh-keyscan <vps>` |
| `VPS_DOSSIER` | `/opt/tmk-partenaire` |
| `VPS_PORT` | seulement s'il n'est pas 22 |

Puis lancer le premier déploiement : `gh workflow run deploiement.yml --ref main`.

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
