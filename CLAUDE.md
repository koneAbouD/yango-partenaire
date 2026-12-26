# CLAUDE.md — Application Partenaire Yango

Spécification de référence : [docs/cahier_des_charges_v2.md](docs/cahier_des_charges_v2.md). Décisions : [docs/adr/](docs/adr/).

## État d'avancement

| Lot | Contenu | État |
| --- | --- | --- |
| 0 — Socle | Dépôt, CI, Docker Compose, authentification (ADR 0013), module `yango` (client, outbox, WireMock, sync chauffeurs, règles de travail, catégories), journal comptable | **Livré** |
| 1 — Dettes | Avances, recharge API, retenue (arrêtée, ADR 0036), remboursements, relances, sync commandes/transactions, `activite_journaliere`, app chauffeur, back-office de base | **Livré** (mobile money : lot 4) |
| 2 — Prospection | Espace prospecteur (inscription hors ligne, photos géolocalisées), validation, création du profil Yango, barème versionné, commissions, relevés | **Livré** (photos : MinIO commun, ADR 0014) |
| 3 — Fidélisation | Niveaux mensuels + règle de travail Yango, moteur de promotions (JSON Schema, budget atomique), versements BONUS/REFERAL, points et échange, cashback, parrainage, offre de bienvenue, écrans chauffeur et back-office | **Livré** |
| 4 — Paiements et pilotage | | À faire |

Ne pas commencer un lot avant que les critères du précédent passent (section 14).

## Commandes

Le projet cible **Java 21** (JaCoCo refuse un JDK plus récent) :

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # macOS
cd backend && mvn verify                            # tests unitaires + intégration + ArchUnit + couverture
cd backend && mvn test -Dtest=OutboxYangoIT         # un seul test
cd mobile/packages/tmk_pin && flutter test          # code d'accès (repris de VTC Manager)
cd mobile/app && flutter analyze && flutter test             # application Flutter
cd mobile/app && API_URL=https://<domaine>/api/v1 ./construire_apk.sh   # APK légers chauffeur et prospecteur
cd ~/Projets/Infrastructures && docker compose up -d   # infra commune (backend et back-office : depuis l'IDE)
```

Docker doit tourner pour les tests d'intégration (Testcontainers PostgreSQL 16).

URLs locales : API `http://localhost:8084/api/v1`, Swagger `http://localhost:8084/swagger-ui.html` (profil `dev`),
back-office `flutter run -d chrome -t lib/main_backoffice.dart --web-port 8086` (aussi sur `http://partenaire.localhost/`),
simulateur Yango : WireMock commun `http://localhost:8085` (mappings `wiremock/mappings/partenaire-yango`).
Keycloak : celui de VTC Manager (`http://localhost:8080`, realm `vtc-manager`) ; clients Partenaire posés par
`REALM=vtc-manager sh ~/Projets/Infrastructures/partenaire/keycloak/configurer.sh` (README de ce dossier ; un realm propre
`partenaire`, non utilisé par défaut en local, se crée par `creer-realm.sh`). Production : realm propre `partenaire`
(ADR 0040), bascule à faire par `deploiement/bascule-realm/README.md`.

## Structure

Architecture **hexagonale**, à l'image de VTC Manager (ADR 0010).

- `backend/` — Spring Boot 3.5, Java 21. Paquet racine `ci.tmk.partenaire` :
  - `application/domain/<fonctionnalité>` — records et enums métier (`credit`, `chauffeur`, `comptabilite`, `yango`,
    `notification`, `activite`, `fidelite`, `prospection`, `common`), **sans Spring** ; règles pures (`RegleCredit`,
    `StatutAvance`, `PalierRelance`, `Gabarit`, `JetonIdempotence`, `CalculCommissions`, `StatutInscription`,
    `ClassementNiveau`, `MoteurRegles`, `PeriodeEvaluation`) ;
  - `application/exception` — `ExceptionMetier` et exceptions métier ;
  - `application/ports` — interfaces : `persistence/*Repository`, `yango/YangoFleetClient`, `notification/EnvoyeurCanal`,
    `event/EvenementPublisher`, `transaction/ExecuteurTransactionnel`, `securite/ChiffrementPort`,
    `stockage/StockageDocuments`, `validation/ValidateurSchema` ;
  - `application/usecases/<fonctionnalité>/*UseCase` — un cas d'usage par classe, méthode `executer(...)` ;
  - `application/services` — logique partagée entre cas d'usage (`JournalComptableService`, `OperationYangoService`,
    `EncaissementService`, `PolitiqueCreditService`, `NotificationService`, `ValidationAvanceService`, `AlertesCompteService`,
    `RecompenseService`) ;
  - `infrastructure/config/UseCaseBeanConfiguration` — câblage des services et cas d'usage (aucun `@Service` dans `application`) ;
  - `infrastructure/persistence/postgresql/adapter/*RepositoryAdapter` — implémentations JdbcClient des ports ;
  - `infrastructure/{yango,notification,event,transaction,scheduler,security,validation,config}` — adaptateurs techniques et jobs ;
  - `interfaces/rest/<fonctionnalité>/` — `*Controller`, `dto/request`, `dto/response`, `mapper` ; `rest/common`, `rest/exception`.
  - Règles vérifiées par `ArchitectureHexagonaleTest` (ArchUnit).
- `backend/src/main/resources/db/migration` — Flyway uniquement ; `resources/schemas` — schémas JSON (règles de promotion).
- `~/Projets/Infrastructures/partenaire/keycloak/` (hors dépôt) — `creer-realm.sh` (realm `partenaire`) et `configurer.sh`
  (clients, rôles et permissions de Partenaire dans un realm donné) ; README dans ce dossier (ADR 0013).
- Hors dépôt, `~/Projets/Infrastructures` (infra commune TMK et Box Africa : PostgreSQL, Keycloak, MinIO, Nginx — ADR 0014) ;
  son compose porte `partenaire-sauvegarde` ; `partenaire/` contient le `.env` lu
  par le backend en profil `dev`, `init-partenaire.sql`, le script Keycloak et la sauvegarde ; mappings Fleet API :
  `wiremock/mappings/partenaire-yango` ; bloc Nginx : `nginx/conf.d/partenaire.conf`. Backend et back-office se
  lancent depuis l'IDE (aucun conteneur).
- `mobile/app` — Flutter, un point d'entrée par cible (ADR 0039) : `lib/main_chauffeur.dart` et `lib/main_prospecteur.dart`
  (Android, `--flavor chauffeur|prospecteur` obligatoire), `lib/main_backoffice.dart` (web), `lib/main.dart` (complète : iOS, développement) :
  - `lib/cibles/` — `cible_*.dart` (espaces de chaque application), `espace_*.dart` (routes d'un public), `routeur.dart` ;
    un code commun n'importe jamais un `espace_*`, sinon tout le code revient dans chaque APK (`test/cibles_test.dart`) ;
  - `lib/core/` — `config`, `error` (`Failure`, `ApiException`), `network/api_client.dart`, `providers`, `theme`, `utils`, `widgets` ;
  - `lib/features/<fonctionnalité>/` — `data/{datasources,models,repositories_impl}`, `domain/{entities,repositories}`,
    `presentation/{providers,pages,widgets}` ; les repositories renvoient `Either<Failure, T>` (fpdart) ;
  - `lib/screens/gestion/` — coquille de navigation du back-office.
- `docs/` — cahier, ADR, `openapi.json`.
- Production : `backend/Dockerfile` et `mobile/Dockerfile.backoffice` (images GHCR poussées par
  `.github/workflows/backend-docker.yml` et `backoffice-docker.yml` à chaque push sur `main`, comme VTC Manager ;
  mise à jour du VPS à la main, ADR 0028), `compose.prod.yml` et
  `.env.example` à la racine (profil `prod`, réseau de l'infrastructure commune). Pas de profil `docker`.

## Conventions

- Identifiants métier en français cohérents avec le cahier (`avance`, `remboursement`, `echeance`…) ; code technique en anglais accepté.
- Montants XOF en `long` / `BIGINT`, jamais de décimales. Conversion vers Yango uniquement dans `MontantYango`.
- Dates `timestamptz` ; fuseau métier `Africa/Abidjan` (`Horaires.FUSEAU_METIER`), injecter `Clock` plutôt qu'appeler `Instant.now()`.
- Aucune valeur métier en dur : plafonds, délais, seuils, barèmes, horaires de jobs en base ou dans `application.yml`.
- Configuration backend par profil, comme VTC Manager : `application.yml` (commun, profil `dev` par défaut),
  `application-dev.yml`, `application-prod.yml` (aucun secret ni adresse par défaut : échec au démarrage si une
  variable manque), `application-test.yml`. Une valeur propre à un environnement va dans le fichier du profil.
- Nouvelle fonctionnalité backend : domaine → port → cas d'usage (+ `@Bean` dans `UseCaseBeanConfiguration`) →
  adaptateur → contrôleur avec DTO et mapper. Le domaine ne dépend jamais de Spring ; `application` ne dépend
  jamais d'`infrastructure` ni d'`interfaces`.
- Accès aux données : `JdbcClient` + SQL explicite dans les adaptateurs (ADR 0001). Pas de JPA.
- Un cas d'usage qui appelle Yango le fait hors transaction, puis enregistre via `ExecuteurTransactionnel`.
- Argent : transactionnel et idempotent. Un appel Yango ne se fait **jamais** dans une transaction SQL ouverte :
  planifier via l'outbox, réagir à `OperationYangoTerminee` (succès ⇒ écriture comptable ; échec ⇒ rien).
- Corrections comptables : `JournalComptableService.contrePasser`, jamais d'`UPDATE`/`DELETE` (trigger).
- Réactions asynchrones : publier via `EvenementPublisher` ; les écouteurs (`infrastructure/event`) appellent un cas d'usage.
- Tests : jamais la vraie Fleet API ; stubs WireMock (`support/StubsYango`) issus des schémas documentés.
  Base `TestIntegration` (PostgreSQL Testcontainers + WireMock). Couverture ≥ 80 % sur `application` et `infrastructure.yango`.
  Préférer des tests unitaires de cas d'usage avec de faux adaptateurs quand la base n'est pas en jeu.
- Erreurs API : `ExceptionMetier(code, message)` → `application/problem+json`, messages en français.
- Saisies (ADR 0020) : tout champ texte d'une requête porte `@Size` et `@Pattern` (`Saisies`, domaine) ; côté
  mobile, filtres et validateurs de `core/utils/saisies.dart`. Plaques : `Immatriculations.valide` (normalisées sans
  espaces ni tirets).
- Changement d'API : relancer `mvn verify` (met à jour `docs/openapi.json`) puis aligner les `data/models` Flutter.
- Flutter : un écran n'appelle jamais Dio ; il passe par le repository de sa fonctionnalité (`.ouEchec()` dans les providers et actions).
- Authentification (ADR 0013) : les applications n'appellent que `/api/v1/auth`, jamais Keycloak. Les rôles sont
  ceux du client `partenaire-backend` (realm partagé avec VTC Manager), jamais ceux du realm. Comptes mobiles au
  format VTC (`225XXXXXXXXXX`, courriel `@chauffeur.tmk.local`). Le chauffeur et le prospecteur connectés sont
  identifiés par leur téléphone (`ChauffeurConnecte.telephone` : claim `telephone`, sinon nom d'utilisateur).
- Le numéro d'un chauffeur créé ne change que par une demande vérifiée au téléphone par un administrateur (ADR 0037),
  jamais par une modification directe ; tout changement ferme les accès de l'ancien numéro (`AccesNumeroService`).
- Code d'accès oublié ou bloqué : nouveau code seulement après validation par un administrateur (ADR 0041).
- Un seul téléphone par compte mobile : le nouveau ferme l'ancien, dont le retour est validé par le back-office
  (ADR 0042).
- Mobile : une sortie de l'application voulue (appareil photo, invite système) passe par
  `GestionnaireSession.sortieAttendue`, sinon elle verrouille la session.
- Données personnelles des dossiers : toujours via `IdentiteService` (chiffrement + empreintes) ; jamais en clair
  dans l'outbox, les logs ou les réponses par défaut (téléphone masqué). Toute lecture en clair est tracée.
- Commissions : la règle vit dans `CalculCommissions` (domaine) ; l'exemple 6.5 de `CalculCommissionsTest`
  doit rester vert à chaque modification du barème ou du calcul.
- Fidélité : toute récompense en FCFA passe par `RecompenseService` (budget atomique, seuil de validation,
  versement par l'outbox, écriture 623-PROMOTIONS / 512-YANGO au succès seulement). Le scénario 8 de
  `FideliteIT` (budget jamais dépassé en concurrence) doit rester vert. Un changement de règle de travail passe
  par l'outbox (`CHANGEMENT_REGLE`), jamais par un appel direct.
- Tests d'intégration : le journal n'est jamais vidé entre tests ; utiliser des comptes (caisse…) propres à chaque test.
- En cas d'ambiguïté : option la plus simple et la plus sûre pour l'argent, consignée dans `docs/adr/`.
- Commits petits et explicites ; une PR par lot avec la checklist de la section 14.
