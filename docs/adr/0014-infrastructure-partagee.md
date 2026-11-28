# ADR 0014 — Infrastructure partagée avec VTC Manager

## Statut

Accepté.

## Contexte

VTC Manager dispose déjà d'une infrastructure commune (`~/Projets/Infrastructures`) : PostgreSQL, Keycloak,
MinIO et Nginx. Partenaire utilise déjà son Keycloak (ADR 0013). Dupliquer les autres services multiplie les
ports, les sauvegardes et la maintenance.

## Décision

- Partenaire ne déploie plus ni PostgreSQL, ni MinIO, ni Nginx. `~/Projets/Infrastructures/partenaire/docker-compose.yml` ne contient que
  ses services propres, branchés sur le réseau externe `${INFRA_NETWORK:-infrastructures_monitoring}`.
- PostgreSQL : base et rôle `partenaire` dédiés, créés par `~/Projets/Infrastructures/partenaire/init-partenaire.sql` (rejouable).
  Aucun accès aux bases de VTC Manager.
- MinIO : bucket `partenaire-documents` ; les photos sont chiffrées par le backend avant envoi
  (`StockageMinioChiffre`, `prospection.stockage=minio`). Le stockage sur fichiers reste disponible
  (`fichiers`, par défaut hors production).
- Nginx : bloc `~/Projets/Infrastructures/nginx/conf.d/partenaire.conf` (`partenaire.localhost` en local), avec résolution DNS
  dynamique pour survivre au redéploiement des conteneurs.

## Conséquences

- Les mises à jour et sauvegardes de PostgreSQL et MinIO suivent l'infrastructure commune ; la sauvegarde
  chiffrée propre à Partenaire (`pg_dump` de sa base) est conservée.
- La mise en place demande quelques actions sur l'infrastructure commune (base, bloc Nginx, options Keycloak),
  décrites dans le README § 3.1.

## Complément (2026-11-26) — fichiers d'exploitation hors du dépôt

- L'infrastructure commune vit dans `~/Projets/Infrastructures` et sert les projets TMK et Box Africa.
- Le dossier `infra/` du dépôt est supprimé, et Partenaire n'a plus de Compose propre : le compose commun porte
  `partenaire-sauvegarde` (scripts dans `~/Projets/Infrastructures/partenaire/`). Les clients Keycloak se posent par
  `partenaire/keycloak/configurer.sh` dans le realm `vtc-manager` (ADR 0013), sans service Compose ; un realm
  propre `partenaire` reste possible (`creer-realm.sh`, choisi par `KEYCLOAK_REALM`), non utilisé par défaut.
- Le simulateur de la Fleet API est le WireMock commun (port 8085, mappings `wiremock/mappings/partenaire-yango`,
  modèles de réponse par le transformateur `response-template`) ; plus de conteneur `wiremock-yango`.
- Backend et back-office ne tournent plus en conteneur en développement : lancés depuis l'IDE, ils lisent
  `~/Projets/Infrastructures/partenaire/.env` (`../../Infrastructures/partenaire/.env` ou `PARTENAIRE_ENV`).
  Le bloc Nginx `partenaire.conf` les joint sur la machine (`host.docker.internal`, ports 8084 et 8086).
- Production : `backend/Dockerfile` (image poussée sur GHCR et déployée par `.github/workflows/deploiement.yml`, ADR 0027) et
  `compose.prod.yml` à la racine du dépôt, branché sur le réseau de l'infrastructure commune, configuré par le
  `.env` de la racine (modèle `.env.example`). Le profil `docker` est supprimé : `prod` porte les adresses
  internes, toutes passées par variables.
- Conséquence : ces fichiers ne sont plus versionnés avec l'application ; les tests d'intégration ne les
  utilisent pas (stubs dans `backend/src/test`, Testcontainers). La CI construit les images du backend et
  du back-office pour vérifier les Dockerfile.
