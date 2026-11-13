# ADR 0014 — Infrastructure partagée avec VTC Manager

## Statut

Accepté.

## Contexte

VTC Manager dispose déjà d'une infrastructure commune (`Box Africa/Infrastructures`) : PostgreSQL, Keycloak,
MinIO et Nginx. Partenaire utilise déjà son Keycloak (ADR 0013). Dupliquer les autres services multiplie les
ports, les sauvegardes et la maintenance.

## Décision

- Partenaire ne déploie plus ni PostgreSQL, ni MinIO, ni Nginx. `infra/docker-compose.yml` ne contient que
  ses services propres, branchés sur le réseau externe `${INFRA_NETWORK:-infrastructures_monitoring}`.
- PostgreSQL : base et rôle `partenaire` dédiés, créés par `infra/partage/init-partenaire.sql` (rejouable).
  Aucun accès aux bases de VTC Manager.
- MinIO : bucket `partenaire-documents` ; les photos sont chiffrées par le backend avant envoi
  (`StockageMinioChiffre`, `prospection.stockage=minio`). Le stockage sur fichiers reste disponible
  (`fichiers`, par défaut hors production).
- Nginx : bloc `infra/partage/nginx-partenaire.conf` (`partenaire.localhost` en local), avec résolution DNS
  dynamique pour survivre au redéploiement des conteneurs.

## Conséquences

- Les mises à jour et sauvegardes de PostgreSQL et MinIO suivent l'infrastructure commune ; la sauvegarde
  chiffrée propre à Partenaire (`pg_dump` de sa base) est conservée.
- La mise en place demande quelques actions sur l'infrastructure commune (base, bloc Nginx, options Keycloak),
  décrites dans le README § 3.1.
