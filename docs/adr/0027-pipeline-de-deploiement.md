# ADR 0027 — Pipeline de déploiement sur le VPS

- Statut : accepté — 28 novembre 2026. Complète les ADR 0005 (images) et 0014 (infrastructure partagée).

## Contexte
Le backend n'était que publié sur GHCR ; la mise en service sur le VPS se faisait à la main, et le back-office
n'avait pas d'image publiée.

## Décisions
- Un seul pipeline, `.github/workflows/deploiement.yml` : **CI verte sur un push de `main`** (`workflow_run`)
  → images du backend et du back-office poussées sur GHCR (tags `latest` et commit court) → déploiement. Une PR ne
  déploie jamais ; `workflow_dispatch` relance le tout depuis `main`.
- `compose.prod.yml` suit celui de VTC Manager (`/opt/tmk-manager/docker-compose-prod.yaml`) : `.env` passé
  par `env_file`, aucun port publié (Nginx joint `partenaire-backend:8080` et `partenaire-backoffice:80` par le
  réseau `opt_infra_net`), limites mémoire, journaux limités (`json-file`, 10 Mo × 5), label `autoheal=true`.
- Déploiement par SSH, dans l'environnement GitHub `production` (approbation manuelle possible dans ses
  réglages) : copie de `compose.prod.yml`, `docker compose pull` puis `up -d` avec `BACKEND_IMAGE` et
  `BACKOFFICE_IMAGE` au tag du commit déployé, puis attente de l'état `healthy` des deux conteneurs (10 minutes au plus, journaux affichés en cas
  d'échec). Un seul déploiement à la fois.
- Le VPS télécharge les images avec le `GITHUB_TOKEN` du job (lecture des paquets), puis se déconnecte : aucun
  jeton durable sur le serveur.
- Secrets de l'environnement `production` : `VPS_HOST`, `VPS_USER`, `VPS_SSH_KEY` (clé dédiée au déploiement),
  `VPS_KNOWN_HOSTS` (empreinte du serveur, vérifiée), `VPS_DOSSIER` (dossier du `.env` de production),
  `VPS_PORT` facultatif. Le `.env` reste sur le serveur, jamais dans le dépôt ni dans GitHub.
- Back-office : conteneur `partenaire-backoffice` (Nginx statique, `/backoffice/`), sur le réseau de
  l'infrastructure commune.

## Conséquences
- Le Nginx de l'infrastructure commune doit router `/backoffice/` vers `http://partenaire-backoffice:80` (bloc
  `nginx/conf.d/partenaire.conf` de la production, hors de ce dépôt).
- Revenir à une version : relancer le compose sur le VPS avec `BACKEND_IMAGE=…-backend:<commit court>` (et
  de même pour le back-office).
- Le `.env` du serveur porte toutes les variables du backend (plus de valeurs par défaut dans le compose) :
  partir de `.env.example`.
