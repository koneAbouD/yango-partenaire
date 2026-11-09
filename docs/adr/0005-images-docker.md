# ADR 0005 — Images Docker et JDK de build

- Statut : accepté — 9 novembre 2026 (lot 0)

- Le projet cible **Java 21**. Sur un poste où Maven tourne avec un JDK plus récent, JaCoCo peut refuser
  d'instrumenter : lancer Maven avec `JAVA_HOME` sur un JDK 21.
- Les images MinIO officielles ne sont plus distribuées librement sur Docker Hub/Quay. MinIO n'est utile
  qu'à partir du lot 2 : il est placé dans le profil Compose `fichiers`. À remplacer, si besoin, par un
  stockage compatible S3 (Garage, SeaweedFS, ou un service S3 managé) avant le lot 2.
- Le simulateur Fleet API (WireMock) est dans le profil `dev` ; il n'est jamais démarré en production.
