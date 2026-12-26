# Application Partenaire Yango

Suivi des avances de recharge des chauffeurs, fidélisation et rémunération des prospecteurs pour un partenaire de
flotte Yango en Côte d'Ivoire, intégrée à la Yango Fleet API.

- Cahier des charges : [docs/cahier_des_charges_v2.md](docs/cahier_des_charges_v2.md)
- Guide de développement : [CLAUDE.md](CLAUDE.md)
- Décisions d'architecture : [docs/adr/](docs/adr/)
- Contrat d'API : [docs/openapi.json](docs/openapi.json) (Swagger en local : `http://localhost:8080/swagger-ui.html`)

Ce guide couvre :

1. [Vue d'ensemble](#1-vue-densemble)
2. [Prérequis](#2-prérequis)
3. [Démarrage en local](#3-démarrage-en-local)
4. [Tester les applications](#4-tester-les-applications)
5. [Déploiement en production](#5-déploiement-en-production)
6. [Application mobile : publication](#6-application-mobile--publication)
7. [Exploitation : sauvegardes, mises à jour, supervision](#7-exploitation--sauvegardes-mises-à-jour-supervision)
8. [Dépannage](#8-dépannage)

---

## 1. Vue d'ensemble

| Composant | Technologie | Rôle | Dossier |
| --- | --- | --- | --- |
| Backend | Spring Boot 3.5, Java 21 | API REST `/api/v1`, connexion (`/api/v1/auth`), jobs planifiés, intégration Fleet API | `backend/` |
| Base de données | **PostgreSQL commun** (infrastructure de VTC Manager) | Base et rôle `partenaire` propres ; migrations Flyway ([ADR 0014](docs/adr/0014-infrastructure-partagee.md)) | `~/Projets/Infrastructures/partenaire/init-partenaire.sql`, `backend/src/main/resources/db/migration` |
| Authentification | **Keycloak de VTC Manager** (realm `vtc-manager`) | Clients propres `partenaire-backend` et `partenaire-admin` ; rôles du client : ADMIN, GESTIONNAIRE, SUPERVISEUR, CHAUFFEUR, PROSPECTEUR ([ADR 0013](docs/adr/0013-authentification-par-le-backend.md)) | `~/Projets/Infrastructures/partenaire/keycloak/configurer.sh` |
| Back-office web | Flutter Web | Gestionnaires et administrateurs, servi sous `/backoffice/` | `mobile/app/lib/main_backoffice.dart` |
| Applications mobiles | Flutter (Android) | Une application chauffeur et une application prospecteur (ADR 0039) ; code d'accès et biométrie | `mobile/app/lib/main_chauffeur.dart`, `mobile/app/lib/main_prospecteur.dart`, `mobile/packages/tmk_pin` |
| Application complète | Flutter (iOS) | Chauffeurs, prospecteurs, gestionnaires | `mobile/app/lib/main.dart` |
| Stockage des photos | **MinIO commun** | Bucket `partenaire-documents`, fichiers chiffrés avant envoi | `StockageMinioChiffre` |
| Reverse proxy | **Nginx commun** | Bloc `partenaire.localhost` : `/api`, `/backoffice` | `~/Projets/Infrastructures/nginx/conf.d/partenaire.conf` |
| Simulateur Yango | WireMock commun (port 8085) | Fleet API simulée, **développement uniquement** | `~/Projets/Infrastructures/wiremock/mappings/partenaire-yango/` |
| Codes de connexion | WhatsApp Cloud API (Meta) | Envoi des codes OTP (journalisés en développement) | — |
| Sauvegardes | `pg_dump` + GPG | Sauvegarde chiffrée quotidienne (service `partenaire-sauvegarde`) | `~/Projets/Infrastructures/partenaire/sauvegarde/` |

```
                ┌──── Nginx commun :80 (server partenaire.localhost) ─────────────┐
 navigateur  →  │ /api/ → backend (IDE, :8084)   / → back-office (flutter run, :8086) │
 / mobile       └─────────────────────────────────────────────────────────────────┘
 backend → PostgreSQL commun (base partenaire)   → MinIO commun (bucket partenaire-documents)
 backend → Keycloak commun, realm vtc-manager (connexion, comptes) — les applications ne lui parlent jamais
 backend → Fleet API Yango (prod) ou WireMock commun (dev) ; WhatsApp Cloud API (codes de connexion)
```

PostgreSQL, Keycloak, MinIO et Nginx sont ceux de l'infrastructure commune TMK et Box Africa
(`~/Projets/Infrastructures`, réseau Docker `infrastructures_monitoring`), comme le simulateur de la Fleet API
(WireMock commun, mappings `wiremock/mappings/partenaire-yango`). Le compose commun porte aussi les deux services
de sauvegarde de Partenaire, `partenaire-sauvegarde` ; le realm Keycloak se crée par `partenaire/keycloak/creer-realm.sh`. En développement, le
backend et le back-office se lancent depuis l'IDE ; leur configuration est dans `~/Projets/Infrastructures/partenaire/.env`.

### Connexion (comme VTC Manager)

- **Chauffeurs et prospecteurs** (mobile) : numéro de téléphone, puis validation du téléphone s'il est nouveau
  (ADR 0015, 0017). Jamais par mot de passe (ADR 0037). Code d'accès oublié : validé par un administrateur (ADR 0041).
- **Gestionnaires et administrateurs** : identifiant (ou courriel) et mot de passe, sur le back-office ou le
  mobile.
- **Mobile** : après la connexion, un code d'accès à 5 chiffres (et, au choix, Face ID ou l'empreinte) rouvre la
  session. L'application se verrouille après 15 minutes d'inactivité ou dès qu'on la quitte.
- Un chauffeur qui a déjà un compte VTC Manager garde le même compte Keycloak (nom d'utilisateur
  `225XXXXXXXXXX`) ; Partenaire y ajoute seulement ses propres rôles.

---

## 2. Prérequis

| Outil | Version | Pour |
| --- | --- | --- |
| Docker + Docker Compose v2 | Docker 24 ou plus | Tout l'environnement ; tests d'intégration (Testcontainers) |
| Java (Temurin) | **21** exactement pour les tests (JaCoCo refuse un JDK plus récent) | Backend |
| Maven | 3.9 | Backend |
| Flutter | 3.41 (Dart 3.11) | Application mobile et back-office |
| Android Studio / Xcode | récents | Émulateur et publication mobile |
| Keycloak de VTC Manager | 26 (options `token-exchange` et `admin-fine-grained-authz:v1`) | Connexion ; en local sur `http://localhost:8080`, realm `vtc-manager` |

Sur macOS, sélectionner Java 21 avant toute commande Maven :

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

---

## 3. Démarrage en local

### 3.1 Infrastructure dans Docker, applications dans l'IDE

1. Démarrer l'infrastructure commune TMK et Box Africa (`~/Projets/Infrastructures`, voir son README) :
   PostgreSQL, Keycloak (port 8080, realm `vtc-manager`), MinIO, Nginx et WireMock. Keycloak doit tourner avec
   les options `--features=token-exchange,admin-fine-grained-authz:v1` (connexion par code).

   ```bash
   cd ~/Projets/Infrastructures && docker compose up -d
   ```

2. Créer le fichier d'environnement de Partenaire (hors Git), lu directement par le backend :

   ```bash
   cd ~/Projets/Infrastructures/partenaire && cp .env.example .env
   ```

   Y renseigner au minimum `DB_PASSWORD`, `MINIO_ACCESS_KEY` et `MINIO_SECRET_KEY` (compte du MinIO commun),
   `PROSPECTION_CLE_CHIFFREMENT` et `PROSPECTION_CLE_EMPREINTE` (16 caractères minimum, **à ne plus changer**
   une fois des dossiers enregistrés), `KEYCLOAK_CLIENT_SECRET` et `KEYCLOAK_ADMIN_CLIENT_SECRET` (à générer :
   `openssl rand -base64 24`), `BACKUP_GPG_PASSPHRASE`.

3. Créer la base et le rôle `partenaire` dans le PostgreSQL commun (script rejouable ; `<admin>` est le
   super-utilisateur de ce PostgreSQL, `keycloak` en local) :

   ```bash
   docker exec -i postgres psql -U <admin> -d postgres -v mdp="'<DB_PASSWORD>'" \
     < ~/Projets/Infrastructures/partenaire/init-partenaire.sql
   ```

4. Poser (ou mettre à jour) les clients Partenaire dans le realm `vtc-manager`, partagé avec VTC Manager
   (ADR 0013) : clients, rôles, claim `telephone`, compte de service. Le script est rejouable et conserve les
   permissions dont VTC Manager se sert ; `KC_ADMIN`, `KC_ADMIN_PASSWORD` sont le compte d'administration de
   Keycloak (`KEYCLOAK_ADMIN*` du `.env` de l'infrastructure), les secrets des clients ceux du `.env` de Partenaire :

   ```bash
   REALM=vtc-manager KC_ADMIN=… KC_ADMIN_PASSWORD=… KEYCLOAK_CLIENT_SECRET=… KEYCLOAK_ADMIN_CLIENT_SECRET=… \
     sh ~/Projets/Infrastructures/partenaire/keycloak/configurer.sh
   ```

   Un realm propre `partenaire` peut aussi être créé par `creer-realm.sh`, puis choisi par `KEYCLOAK_REALM`
   (voir `~/Projets/Infrastructures/partenaire/keycloak/README.md`).

5. **Backend**, depuis l'IDE (classe `PartenaireApplication`) ou le terminal. Sans profil précisé, le profil
   `dev` est actif ; il lit `~/Projets/Infrastructures/partenaire/.env` (ou le fichier désigné par
   `PARTENAIRE_ENV`), depuis la racine du dépôt comme depuis `backend/`, et vise les services publiés sur la
   machine : PostgreSQL sur `POSTGRES_PORT` (5432), MinIO sur `MINIO_PORT` (9000), WireMock sur `WIREMOCK_PORT`
   (8085), Keycloak sur `KEYCLOAK_URL_LOCALE` (`http://localhost:8080`). Il écoute sur `BACKEND_PORT` (8084).

   ```bash
   cd backend
   export JAVA_HOME=$(/usr/libexec/java_home -v 21)
   mvn spring-boot:run
   ```

6. **Back-office web**, depuis l'IDE ou le terminal :

   ```bash
   cd mobile/app
   flutter run -d chrome -t lib/main_backoffice.dart --web-port 8086 \
     --dart-define=API_URL=http://localhost:8084/api/v1
   ```

   Avec `--web-port 8086`, il est aussi servi par le Nginx commun sur `http://partenaire.localhost/` (bloc
   `~/Projets/Infrastructures/nginx/conf.d/partenaire.conf` ; dans ce cas
   `--dart-define=API_URL=http://partenaire.localhost/api/v1`).

7. **Application mobile** : sans `--dart-define`, elle vise le backend de la machine de développement (port
   8084), via `10.0.2.2` depuis l'émulateur Android et `localhost` depuis le simulateur iOS. Pour un téléphone
   réel, indiquer l'adresse IP de la machine sur le réseau local (le backend lancé depuis l'IDE écoute sur
   toutes les interfaces) :

   ```bash
   cd mobile/app
   flutter run --flavor chauffeur -t lib/main_chauffeur.dart \
     --dart-define=API_URL=http://192.168.1.10:8084/api/v1
   ```

   Application prospecteur : `--flavor prospecteur -t lib/main_prospecteur.dart`. Sur iPhone : `-t lib/main.dart`, sans `--flavor`.

   L'application ne parle qu'au backend, jamais à Keycloak : aucune adresse de Keycloak n'est à lui donner.

8. Vérifier :

   ```bash
   curl -s localhost:8084/actuator/health                                   # {"status":"UP"...}
   curl -s -o /dev/null -w '%{http_code}\n' localhost:8084/api/v1/niveaux   # 401 : l'API exige un jeton
   ```

| URL | Service |
| --- | --- |
| `http://localhost:8084/api/v1` | API (8084 : 8080 Keycloak commun, 8081 backend de VTC, 8082-8083 Immobilier Manager) |
| `http://localhost:8084/swagger-ui.html` | Documentation interactive de l'API (profil `dev`) |
| `http://partenaire.localhost/` | Back-office lancé sur le port 8086, via le Nginx commun |
| `http://localhost:8080` | Keycloak commun (console d'administration) |
| `http://localhost:8085/__admin/mappings` | WireMock commun (Fleet API simulée et autres projets) |

**Ports déjà occupés** : changer `BACKEND_PORT` ou `WIREMOCK_PORT` dans `~/Projets/Infrastructures/partenaire/.env`.

### 3.2 Premiers pas après le démarrage

1. **Gestionnaires et administrateurs** : dans la console Keycloak de VTC Manager, realm `vtc-manager`.
   - Créer l'utilisateur dans *Users*, ou reprendre un compte VTC existant.
   - L'onglet *Role mapping* → *Assign role* → filtre *Filter by clients*, puis choisir le rôle `ADMIN`,
     `GESTIONNAIRE` ou `SUPERVISEUR` du client `partenaire-backend`.
   - Les rôles du realm, ceux de VTC Manager, ne donnent aucun droit dans Partenaire.
2. **Chauffeurs et prospecteurs** : rien à créer dans Keycloak. À la première connexion par code, le backend
   crée le compte, ou reprend celui de VTC Manager, et lui donne le rôle `CHAUFFEUR` ou `PROSPECTEUR`.
   - Un chauffeur doit être une fiche active synchronisée depuis Yango. Un prospecteur doit être créé au
     préalable dans le back-office (*Prospecteurs*).
   - En local, le code n'est pas envoyé par WhatsApp : il est écrit dans les logs du backend.

     Chercher « Code de connexion » dans la console du backend (IDE ou terminal).

3. **Référentiel Yango** : se connecter au back-office en administrateur, page *Intégration Yango*.
   - Synchroniser les règles de travail, puis les catégories de transactions, puis les chauffeurs. Équivalent
     API : `POST /api/v1/yango/sync/REGLES_TRAVAIL`, `/CATEGORIES`, `/CHAUFFEURS?complete=true`.
   - Marquer la ou les catégories `COMMISSION_PARC` (calcul de la marge).
4. **Fidélité** : page *Niveaux*, pour vérifier les seuils et renseigner l'identifiant Yango de la règle de
   travail de chaque niveau. *Promotions* permet de créer une première règle.

### 3.3 Profils de configuration du backend

À l'image de VTC Manager, la configuration est répartie dans `backend/src/main/resources` :

| Fichier | Profil | Usage |
| --- | --- | --- |
| `application.yml` | tous | Configuration commune : règles métier, horaires des jobs, résilience Yango, Actuator. Fixe `dev` comme profil par défaut. |
| `application-dev.yml` | `dev` | Poste local. Valeurs par défaut pour la base, le Keycloak local de VTC Manager (8080, realm `vtc-manager`) et le simulateur Yango, clés de chiffrement de développement, SMS et codes WhatsApp écrits dans les logs, logs `DEBUG`. |
| `application-prod.yml` | `prod` | Serveur. **Aucune valeur par défaut** pour la base, Keycloak (adresse et secrets des clients), la Fleet API, le lien de paiement et les clés : une variable absente empêche le démarrage. Swagger désactivé, logs JSON, SMS par passerelle `HTTP`, codes par WhatsApp. |
| `application-test.yml` | `test` | Tests automatisés (`@ActiveProfiles("test")`). Base Testcontainers, WireMock, jobs planifiés désactivés, clés de test. |

Choisir le profil :

- variable d'environnement `SPRING_PROFILES_ACTIVE` (configuration de lancement de l'IDE), ou rien pour `dev` ;
- en production, `prod`, fixé par l'image Docker (`backend/Dockerfile`, `compose.prod.yml`).

Les variables d'environnement l'emportent toujours sur les valeurs des fichiers.

---

## 4. Tester les applications

### 4.1 Tests automatisés

Ce sont les mêmes commandes qu'en CI ([.github/workflows/ci.yml](.github/workflows/ci.yml)). Docker doit tourner :
les tests d'intégration démarrent un PostgreSQL 16 jetable (Testcontainers). La vraie Fleet API n'est
**jamais** appelée : elle est simulée par WireMock.

```bash
# Backend : unitaires + intégration + architecture (ArchUnit) + couverture JaCoCo ≥ 80 %
cd backend && mvn verify

# Un seul test, ou une seule méthode
cd backend && mvn test -Dtest=FideliteIT
cd backend && mvn test -Dtest='FideliteIT#scenario8*'

# Code d'accès (paquet tmk_pin, repris de VTC Manager)
cd mobile/packages/tmk_pin && flutter analyze && flutter test

# Application Flutter : analyse statique + tests unitaires et widgets
cd mobile/app && flutter analyze && flutter test

# Build du back-office comme en production
cd mobile/app && flutter build web -t lib/main_backoffice.dart --base-href /backoffice/
```

Rapports produits par `mvn verify` :

| Rapport | Emplacement |
| --- | --- |
| Résultats des tests | `backend/target/surefire-reports/` |
| Couverture | `backend/target/site/jacoco/index.html` |
| Contrat d'API | `docs/openapi.json`, régénéré par `OpenApiExportIT` (à commiter s'il change) |

**Scénarios d'acceptation du cahier (section 14) et tests qui les couvrent :**

| Scénario | Test |
| --- | --- |
| 1, 2 : plafond de crédit, demandes simultanées | `CreditIT` |
| 3, 4 : refus Yango, coupure réseau et jeton d'idempotence | `CreditIT`, `OutboxYangoIT` |
| 5, 6 : retenue avec `balance_min`, imputation FIFO | `CreditIT` |
| 7 : chauffeur licencié → contentieux | `CreditIT` |
| 8 : budget de promotion jamais dépassé | `FideliteIT.scenario8_…` |
| 9 : commission négative après fraude | `ProspectionIT` |
| 10 : contrôle du journal sur 1 000 opérations | `JournalComptableServiceIT` |
| Connexion : code WhatsApp, comptes partagés avec VTC, échange de jetons, rafraîchissement | `AuthentificationIT`, `AuthApiIT`, `connexion_page_test.dart` |
| Exemple 6.5 des commissions (72 000 et 15 000 FCFA) | `CalculCommissionsTest` |

### 4.2 Tests manuels en local (avec le simulateur Yango)

Le simulateur (`~/Projets/Infrastructures/partenaire/wiremock/mappings`) répond toujours avec succès : profils
chauffeurs, commandes, transactions, solde, écriture de transaction (`success`), création de profil, changement
de règle de travail.

| Parcours | Étapes |
| --- | --- |
| Synchronisation | Back-office *Intégration Yango* → synchroniser ; les chauffeurs simulés apparaissent dans *Chauffeurs*. |
| Avance (lot 1) | Sur le mobile, saisir le numéro d'un chauffeur synchronisé, puis le code écrit dans les logs du backend ; choisir un code d'accès, puis *Demander une recharge*. Valider dans *Avances* : la recharge part par l'outbox, la dette apparaît une fois Yango confirmé. |
| Remboursement | *Chauffeurs* → fiche → encaissement en espèces ; vérifier l'échéance soldée et l'historique du chauffeur. |
| Prospection (lot 2) | Créer un prospecteur, se connecter sur le mobile avec son téléphone, saisir un dossier (photos à l'appareil, mode hors ligne possible), puis le valider dans *Inscriptions* : le profil est créé chez Yango (simulé). |
| Fidélité (lot 3) | Créer une promotion dans *Promotions* ; consulter *Ma fidélité* côté chauffeur ; valider une prime dans *Récompenses* ; modifier un niveau dans *Niveaux*. |

Les jobs (évaluation des promotions, classement des niveaux, cashback, relances…) suivent les horaires de
`application.yml` (`*-cron`). Pour les essayer sans attendre, utiliser les tests d'intégration, ou lancer le
backend depuis l'IDE (§ 3.1) en réduisant l'horaire concerné. Par exemple, pour évaluer les promotions chaque
minute :

```bash
FIDELITE_JOBS_PROMOTIONS_CRON="0 * * * * *" mvn spring-boot:run
```

**Contrôles rapides de l'API** :

```bash
curl -s localhost:8084/actuator/health/readiness        # UP
curl -s -o /dev/null -w '%{http_code}\n' localhost:8084/api/v1/promotions   # 401 sans jeton
```

Pour appeler l'API avec un jeton, le demander au backend puis le coller dans Swagger (*Authorize*) :

```bash
curl -s -H 'Content-Type: application/json' localhost:8084/api/v1/auth/connexion \
  -d '{"identifiant": "gestionnaire.a", "motDePasse": "…"}'      # → jetonAcces, jetonRafraichissement
```

---

## 5. Déploiement en production

Le backend (`backend/Dockerfile`) et le back-office (`mobile/Dockerfile.backoffice`) tournent en production
dans deux conteneurs, `partenaire-backend` et `partenaire-backoffice`. À chaque push sur `main`,
`.github/workflows/backend-docker.yml` et `backoffice-docker.yml` (comme VTC Manager) poussent leurs images
publiques sur GHCR (`ghcr.io/koneaboud/yango-partenaire-backend` et `-backoffice`, tags `latest`, `main` et
commit court) ; le VPS se met à jour à la main par `docker compose pull && up -d` (ADR 0028). Elles sont
lancées par `compose.prod.yml` (racine du dépôt, sur le modèle du compose de VTC Manager) avec le `.env` de
la racine (modèle `.env.example`), passé tel quel au backend. Aucun port n'est publié : Nginx joint
`partenaire-backend:8080` et `partenaire-backoffice:80` par le réseau `opt_infra_net`.

**VPS de production (`tmk.camdvr.org`)** : suivre [deploiement/README.md](deploiement/README.md), écrit pour son
infrastructure (`/opt/docker-compose.yml` : PostgreSQL `timescaledb`, Keycloak sous `/keycloak`, réseau
`opt_infra_net`). La suite de cette section décrit un serveur générique.

La cible décrite ici est le serveur de l'infrastructure commune de VTC Manager (PostgreSQL, Keycloak, MinIO,
Nginx), sur lequel Partenaire ajoute ses conteneurs, derrière un nom de domaine en HTTPS.
Exemple utilisé dans la suite : `partenaire.exemple.ci`.

### 5.1 Préparer le serveur

1. Serveur Linux (Ubuntu 24.04 ou équivalent), 4 vCPU, 8 Go de RAM et 80 Go de disque conseillés ; Docker et
   le plugin Compose installés.
2. DNS : un enregistrement `A` de `partenaire.exemple.ci` vers l'adresse IP du serveur.
3. Pare-feu : n'ouvrir que les ports 22, 80 et 443.

   ```bash
   ufw allow 22,80,443/tcp && ufw enable
   ```

4. Récupérer le code :

   ```bash
   git clone https://github.com/koneAbouD/yango-partenaire.git /opt/partenaire
   ```

5. Installer à côté le dossier `partenaire/` de l'infrastructure commune (`init-partenaire.sql`, script
   Keycloak, sauvegarde) dans `/opt/infrastructures/partenaire`, comme en local dans `~/Projets/Infrastructures`.
   Il n'est pas dans le dépôt : le copier depuis le poste de développement, sans son `.env`.
6. Si le paquet GHCR est privé : `docker login ghcr.io` avec un jeton GitHub qui a le droit `read:packages`.

### 5.2 Configurer `/opt/partenaire/.env` de production

Partir de `.env.example` (racine du dépôt) ; `compose.prod.yml` refuse de démarrer si une variable obligatoire
manque :

```bash
cd /opt/partenaire && cp .env.example .env && chmod 600 .env
```

Puis renseigner les variables :

| Variable | Valeur de production |
| --- | --- |
| `INFRA_NETWORK` | Réseau Docker de l'infrastructure commune (`docker network ls`) : `opt_infra_net` |
| `BACKEND_IMAGE`, `BACKOFFICE_IMAGE` | Images GHCR avec leur tag (`…:latest` ou `…:<commit court>`) ; le pipeline impose celles du commit déployé |
| `DB_URL` | `jdbc:postgresql://postgres:5432/partenaire` (nom du service PostgreSQL sur le réseau commun) |
| `DB_PASSWORD` | Mot de passe fort du rôle `partenaire` (`openssl rand -base64 32`), créé par `/opt/infrastructures/partenaire/init-partenaire.sql` |
| `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY` | Compte du MinIO commun, de préférence un compte dédié limité au bucket `partenaire-documents` |
| `KEYCLOAK_AUTH_SERVER_URL` | Adresse du Keycloak de VTC Manager vue depuis le serveur Partenaire (réseau interne si possible) |
| `KEYCLOAK_ISSUER_URI` | `iss` de ses jetons : son adresse publique suivie de `/realms/partenaire` ([ADR 0040](docs/adr/0040-realm-keycloak-propre.md)) |
| `KEYCLOAK_REALM` | `partenaire` |
| `KEYCLOAK_JWK_SET_URI` | Clés de signature par le réseau interne : `http://keycloak:8080/realms/partenaire/protocol/openid-connect/certs` |
| `KEYCLOAK_CLIENT_SECRET`, `KEYCLOAK_ADMIN_CLIENT_SECRET` | Secrets des clients `partenaire-backend` et `partenaire-admin`, forts et distincts |
| `WHATSAPP_ENABLED`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_TEMPLATE_NAME` | WhatsApp Cloud API (Meta) : `true`, numéro et jeton du compte WhatsApp Business, modèle d'authentification (`otp_login`, comme VTC Manager) |
| `YANGO_BASE_URL` | `https://fleet-api.yango.tech` |
| `YANGO_CLIENT_ID`, `YANGO_API_KEY`, `YANGO_PARK_ID` | Identifiants générés dans le Control room Yango → Paramètres → API (rôle « Directeur ») |
| `YANGO_MODE` | `API` ; `MANUEL` si la clé n'a pas le droit d'écrire des transactions (saisie dans le Control room) |
| `PROSPECTION_CLE_CHIFFREMENT`, `PROSPECTION_CLE_EMPREINTE` | Secrets de 32 caractères ou plus, **conservés hors du serveur** : les perdre rend les dossiers illisibles |
| `PROSPECTION_WORK_RULE_BIENVENUE`, `FIDELITE_WORK_RULE_STANDARD` | Identifiants Yango des règles de travail « bienvenue » et « standard » |
| `SMS_FOURNISSEUR`, `SMS_URL`, `SMS_JETON`, `SMS_EXPEDITEUR` | Passerelle SMS des relances (`HTTP`) |
| `NOTIFICATION_LIEN_PAIEMENT` | Lien de paiement inséré dans les relances |

La phrase de chiffrement des sauvegardes (`BACKUP_GPG_PASSPHRASE`) reste dans
`/opt/infrastructures/partenaire/.env`, lu par le service `partenaire-sauvegarde`. Le profil `prod` est fixé par
l'image.

Ne jamais commiter ces fichiers. Le simulateur WireMock n'est **pas** démarré en production : ne pas activer le
profil `dev`.

### 5.3 Activer HTTPS

Le bloc `/opt/infrastructures/nginx/conf.d/partenaire.conf` écoute en HTTP et vise des applications lancées
sur la machine (`host.docker.internal`). En production, TLS se termine dans le Nginx commun, comme pour VTC
Manager. Le bloc de production est prêt dans `deploiement/nginx-partenaire.conf` (`partenaire.tmk.camdvr.org`) :
`/api/` et `/actuator/health` vers `partenaire-backend:8080`, `/backoffice/` vers `partenaire-backoffice:80`,
`/` redirigé vers le back-office ; résolution des conteneurs à chaque requête, pour que Nginx démarre même si
Partenaire est arrêté. Le copier dans le Nginx du VPS, ajouter le domaine au bloc `listen 80` et au certificat,
puis `docker exec nginx nginx -t && docker exec nginx nginx -s reload`. Les étapes ci-dessous ne servent que pour
un serveur sans certificat.

1. Obtenir un certificat Let's Encrypt, par exemple avec certbot en mode autonome avant le premier démarrage :

   ```bash
   apt install certbot
   certbot certonly --standalone -d partenaire.exemple.ci
   ```

2. Ajouter au service `nginx` du compose de l'infrastructure commune :
   - le montage `/etc/letsencrypt:/etc/letsencrypt:ro` ;
   - le port `443:443`.
3. Dans `nginx.conf` :
   - ajouter un bloc `listen 443 ssl;` avec `ssl_certificate` et `ssl_certificate_key` (fichiers
     `/etc/letsencrypt/live/partenaire.exemple.ci/`) ;
   - garder les mêmes `location` ;
   - faire du bloc `listen 80` une simple redirection : `return 301 https://$host$request_uri;`.
4. Renouvellement automatique : une tâche `cron` qui lance `certbot renew`, puis `docker compose restart nginx`.

### 5.4 Démarrer

```bash
cd /opt/partenaire
docker compose -f compose.prod.yml --env-file .env pull     # image publiée par la CI
docker compose -f compose.prod.yml --env-file .env up -d    # ensuite, le pipeline de déploiement s'en charge
docker compose -f compose.prod.yml ps
curl -s https://partenaire.exemple.ci/actuator/health
```

- Les migrations Flyway s'appliquent au démarrage du backend.
- Le back-office et l'application mobile n'ont aucune adresse de Keycloak : ils ne parlent qu'au backend.

### 5.5 Configurer Keycloak en production

Partenaire utilise le Keycloak de VTC Manager, dans un realm propre, `partenaire`
([ADR 0040](docs/adr/0040-realm-keycloak-propre.md)). Un serveur encore sur le realm `vtc-manager` se bascule par
[deploiement/bascule-realm/README.md](deploiement/bascule-realm/README.md).

1. Vérifier que ce Keycloak a les options `token-exchange` et `admin-fine-grained-authz:v1` : VTC Manager en a
   déjà besoin pour sa connexion par code.
2. Créer ou mettre à jour le realm et ses clients (rejouable, à relancer après un changement de secret) avec
   `deploiement/keycloak/creer-realm.sh` : commande dans [deploiement/README.md](deploiement/README.md), étape 4.
   Le script met en place :
   - le realm : connexion seulement, règle de mot de passe, identifiants non modifiables ;
   - `partenaire-backend` (mot de passe, rafraîchissement) et ses rôles ADMIN, GESTIONNAIRE, SUPERVISEUR,
     CHAUFFEUR et PROSPECTEUR ;
   - le compte de service `partenaire-admin` (comptes, rôles, échange de jetons).
3. Donner aux gestionnaires et administrateurs le rôle du client `partenaire-backend` voulu (§ 3.2). Les
   chauffeurs et prospecteurs reçoivent le leur à leur première connexion.
4. WhatsApp Cloud API : faire valider par Meta un modèle de catégorie *Authentication* (code dans le corps,
   bouton « copier le code »), le même que celui de VTC Manager peut servir, puis renseigner les variables
   `WHATSAPP_*`.
5. Faire les premiers pas du § 3.2 : synchronisation Yango, catégorie `COMMISSION_PARC`, niveaux.

### 5.6 Vérifications après déploiement

```bash
curl -s https://partenaire.exemple.ci/actuator/health                              # UP
curl -s -o /dev/null -w '%{http_code}\n' https://partenaire.exemple.ci/api/v1/niveaux   # 401
curl -s -o /dev/null -w '%{http_code}\n' https://partenaire.exemple.ci/backoffice/      # 200
docker compose -f compose.prod.yml logs partenaire-backend | grep -c '"level":"ERROR"'                             # 0
```

Puis, en fonctionnel :

- connexion au back-office avec un compte gestionnaire ;
- synchronisation Yango sans erreur (*Intégration Yango* : état des flux) ;
- connexion d'un chauffeur réel par code WhatsApp sur le mobile, puis choix du code d'accès.

Commencer avec un petit montant d'avance pour valider la chaîne recharge → confirmation Yango → écriture
comptable avant d'ouvrir le service à tout le parc.

---

## 6. Application mobile : publication

L'application ne parle qu'au backend et ne contient aucun secret. Son adresse est fixée à la compilation par
`--dart-define=API_URL`.

**Android** (Play Store) :

1. Créer une clé de signature :

   ```bash
   keytool -genkey -v -keystore ~/partenaire-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias partenaire
   ```

2. Déclarer la clé dans `android/key.properties` (hors Git), puis remplacer la signature `debug` du bloc
   `release` de `android/app/build.gradle.kts` par cette clé.
3. Construire l'archive :

   ```bash
   cd mobile/app
   API_URL=https://partenaire.exemple.ci/api/v1 ./construire_aab.sh chauffeur     # puis prospecteur
   ```

4. Publier `build/app/outputs/bundle/<public>Release/app-<public>-release.aab` dans la Play Console (piste de test
   interne d'abord), une fiche par application. Pour une distribution directe, `./construire_apk.sh` avec la même `API_URL`.

**iOS** (App Store) :

```bash
cd mobile/app
flutter build ipa --release -t lib/main.dart \
  --dart-define=API_URL=https://partenaire.exemple.ci/api/v1
```

Puis envoyer l'archive avec Xcode ou Transporter (TestFlight d'abord). L'autorisation Face ID
(`NSFaceIDUsageDescription`) est déclarée dans `ios/Runner/Info.plist`.

Avant publication, tester sur un vrai téléphone :

- connexion par code WhatsApp, choix du code d'accès, déverrouillage par Face ID ou empreinte ;
- demande d'avance ;
- saisie d'un dossier prospecteur hors ligne puis envoi.

---

## 7. Exploitation : sauvegardes, mises à jour, supervision

**Sauvegardes chiffrées.** Ce sont des sauvegardes quotidiennes de la base `partenaire` (gzip + GPG AES-256),
conservées 30 jours dans le volume `sauvegardes`. La base de Keycloak est sauvegardée avec l'infrastructure de
VTC Manager. Ajouter au `crontab` du serveur :

```cron
0 3 * * * cd /opt/infrastructures && docker compose --profile partenaire-sauvegarde run --rm partenaire-sauvegarde
```

Copier régulièrement ces fichiers **hors du serveur** (stockage objet, autre machine). Les photos de
prospection (bucket MinIO `partenaire-documents`) sont déjà chiffrées : les sauvegarder avec le MinIO commun.

**Restauration** (à tester chaque mois sur une machine de test) :

```bash
gpg -d partenaire-AAAAMMJJTHHMMSSZ.sql.gz.gpg | gunzip | \
  docker exec -i postgres psql -U partenaire -d partenaire
```

**Mise à jour** :

```bash
cd /opt/infrastructures && docker compose --profile partenaire-sauvegarde run --rm partenaire-sauvegarde   # sauvegarde avant mise à jour
cd /opt/partenaire && git pull
docker compose -f compose.prod.yml --env-file .env pull && docker compose -f compose.prod.yml --env-file .env up -d
```

Les migrations Flyway sont appliquées automatiquement ; elles ne sont jamais modifiées après livraison (une
correction se fait par une nouvelle migration). Pour revenir en arrière :

1. `BACKEND_IMAGE=ghcr.io/koneaboud/yango-partenaire-backend:<commit précédent>` (et `BACKOFFICE_IMAGE`) dans
   `.env`, puis `docker compose -f compose.prod.yml --env-file .env up -d` ;
2. si une migration incompatible a été appliquée, restaurer la sauvegarde prise avant la mise à jour.

**Supervision** :

- Santé : `/actuator/health/readiness` et `/actuator/health/liveness` (les seules routes Actuator publiques).
- Métriques Prometheus : `/actuator/prometheus` sur le port 8080 du conteneur backend (non relayé par Nginx), avec un
  jeton du rôle `ADMIN`.
- Logs JSON (Logstash) : `docker compose -f compose.prod.yml logs -f partenaire-backend`.
- Alertes métier (échecs Yango, saisies manuelles, récompenses à valider) : page *Alertes* du back-office.
- Contrôle comptable : le job nocturne compare `solde_chauffeur` au journal ; tout écart déclenche une alerte.

---

## 8. Dépannage

| Symptôme | Cause et solution |
| --- | --- |
| Backend : `password authentication failed for user "partenaire"` | Rôle absent ou mot de passe différent de `DB_PASSWORD` : rejouer `~/Projets/Infrastructures/partenaire/init-partenaire.sql` (§ 3.1), qui recrée ou met à jour le rôle. |
| Connexion : « Service de connexion indisponible » (503) | Le backend n'atteint pas Keycloak, ou un client manque : vérifier `KEYCLOAK_AUTH_SERVER_URL` (`http://keycloak:8080` sur le réseau commun) et relancer `configurer.sh`. Le détail est dans la console du backend. |
| Connexion : « Identifiant ou mot de passe incorrect » alors qu'il est bon | Secret `KEYCLOAK_CLIENT_SECRET` différent de celui du client dans Keycloak : relancer `configurer.sh`. Un compte sans courriel est refusé (« Account is not fully set up »). |
| Toutes les requêtes en 401 après la connexion | `KEYCLOAK_ISSUER_URI` ne correspond pas à l'`iss` des jetons (adresse publique configurée dans le Keycloak de VTC Manager). |
| Un gestionnaire VTC n'a pas accès à Partenaire | Normal : seuls les rôles du client `partenaire-backend` comptent (§ 3.2). |
| Code WhatsApp jamais reçu | `WHATSAPP_ENABLED=false` : le code est dans la console du backend. Sinon, l'échec d'envoi Meta est journalisé par le backend. |
| « Aucun chauffeur du parc ne correspond à ce compte » | Le numéro du compte (nom d'utilisateur `225…`) ne correspond à aucune fiche active synchronisée : relancer la synchronisation des chauffeurs. |
| `http://partenaire.localhost/` renvoie 502 | Backend (8084) ou back-office (`--web-port 8086`) non lancé sur la machine ; après une modification du bloc `partenaire.conf` : `docker exec nginx nginx -s reload`. |
| Opérations Yango en `SAISIE_MANUELLE` | `YANGO_MODE=MANUEL`, ou clé API sans droit d'écriture : faire l'opération dans le Control room puis la confirmer dans *Intégration Yango*. |
| `mvn verify` échoue sur JaCoCo | Java plus récent que 21 : `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`. |
| Tests d'intégration : `Could not find a valid Docker environment` | Docker n'est pas démarré (Testcontainers). |
