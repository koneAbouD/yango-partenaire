# ADR 0028 — Images publiques, mise à jour du VPS à la main

- Statut : accepté — 29 novembre 2026. Remplace le pipeline et le déploiement SSH de l'ADR 0027 (le compose de
  production, le bloc Nginx et la procédure `deploiement/` restent valables).

## Contexte
Le pipeline de l'ADR 0027 (`deploiement.yml`) déployait par SSH et demandait cinq secrets dans l'environnement
GitHub `production`, jamais renseignés : le job échouait à la copie du compose. Images privées, le VPS ne pouvait
pas non plus les télécharger à la main sans jeton GHCR. VTC Manager, sur le même VPS, fonctionne autrement.

## Décisions
- Comme VTC Manager : un workflow par image, `.github/workflows/backend-docker.yml` et `backoffice-docker.yml`,
  copies de `backend-docker.yml` de VTC Manager (job « Build & push »). Déclenchement : push sur `main` touchant
  `backend/**` (resp. `mobile/**`), tags `v*.*.*`, ou à la demande. Tags : `latest`, `main`, commit court, semver.
- Images **publiques** sur GHCR (réglage du paquet, irréversible) : elles ne contiennent aucun secret ; la
  configuration de production reste dans le `.env` du VPS.
- Pas de déploiement automatique : `docker compose pull && up -d` sur le VPS (`deploiement/README.md`, étape 6).
  Aucun secret SSH dans GitHub ; l'environnement `production` n'est plus utilisé.

## Conséquences
- Une image est publiée sans attendre la CI (comme VTC Manager). La mise en production restant manuelle, vérifier
  que la CI du commit est verte avant le `pull` sur le VPS.
- Revenir à une version : `BACKEND_IMAGE=…-backend:<commit court>` (et `BACKOFFICE_IMAGE`) devant `up -d`.
