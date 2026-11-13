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
| Backend | Spring Boot 3.5, Java 21 | API REST `/api/v1`, jobs planifiés, intégration Fleet API | `backend/` |
| Base de données | PostgreSQL 16 | Données métier (`partenaire`) et Keycloak (`keycloak`) ; migrations Flyway | `backend/src/main/resources/db/migration` |
| Authentification | Keycloak 26 + module « téléphone + code SMS » | Realm `partenaire`, rôles ADMIN, GESTIONNAIRE, SUPERVISEUR, CHAUFFEUR, PROSPECTEUR | `keycloak/` |
| Back-office web | Flutter Web | Gestionnaires et administrateurs, servi sous `/backoffice/` | `mobile/app/lib/main_backoffice.dart` |
| Application mobile | Flutter (Android, iOS) | Chauffeurs, prospecteurs, gestionnaires en mobilité | `mobile/app/lib/main.dart` |
| Reverse proxy | Nginx | Point d'entrée unique : `/api`, `/backoffice`, `/realms` | `infra/nginx/` |
| Simulateur Yango | WireMock | Fleet API simulée, **développement uniquement** (profil `dev`) | `infra/wiremock/` |
| Sauvegardes | `pg_dump` + GPG | Sauvegarde chiffrée quotidienne (profil `sauvegarde`) | `infra/sauvegarde/` |

```
                       ┌──────────────── Nginx :80/:443 ────────────────┐
 navigateur / mobile → │ /backoffice/ → backoffice   /api/ → backend    │
                       │ /realms/     → keycloak                          │
                       └──────────────────────────────────────────────────┘
 backend → PostgreSQL (partenaire)       keycloak → PostgreSQL (keycloak)
 backend → Fleet API Yango (prod) ou wiremock-yango (dev)
```

Tous les services sont décrits dans [infra/docker-compose.yml](infra/docker-compose.yml). Les ports de PostgreSQL,
Keycloak, du backend et de WireMock ne sont publiés que sur `127.0.0.1`, et seul Nginx est exposé.

---

## 2. Prérequis

| Outil | Version | Pour |
| --- | --- | --- |
| Docker + Docker Compose v2 | Docker 24 ou plus | Tout l'environnement ; tests d'intégration (Testcontainers) |
| Java (Temurin) | **21** exactement pour les tests (JaCoCo refuse un JDK plus récent) | Backend, module Keycloak |
| Maven | 3.9 | Backend, module Keycloak |
| Flutter | 3.41 (Dart 3.11) | Application mobile et back-office |
| Android Studio / Xcode | récents | Émulateur et publication mobile |

Sur macOS, sélectionner Java 21 avant toute commande Maven :

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

---

## 3. Démarrage en local

### 3.1 Tout l'environnement avec Docker (recommandé)

1. Créer le fichier d'environnement (hors Git) :

   ```bash
   cd infra
   cp .env.example .env
   ```

2. Renseigner dans `infra/.env` au minimum :

   - `POSTGRES_PASSWORD`, et `DB_PASSWORD` avec **la même valeur** (le backend se connecte avec le compte
     `partenaire`) ;
   - `KEYCLOAK_DB_PASSWORD`, `KC_ADMIN_PASSWORD`, `BACKUP_GPG_PASSPHRASE`, `MINIO_ROOT_PASSWORD` ;
   - `PROSPECTION_CLE_CHIFFREMENT` et `PROSPECTION_CLE_EMPREINTE` : 16 caractères minimum, **à ne plus changer**
     une fois des dossiers enregistrés.

   Pour générer des valeurs aléatoires :

   ```bash
   openssl rand -base64 24
   ```

   Laisser `YANGO_BASE_URL` sur le simulateur (`http://wiremock-yango:8080`) et passer
   `SPRING_PROFILES_ACTIVE=dev` (Swagger, logs lisibles ; voir [§ 3.4](#34-profils-de-configuration-du-backend)).

3. Démarrer, simulateur Yango compris :

   ```bash
   docker compose --profile dev up -d --build
   ```

   Le premier build prend plusieurs minutes (Maven, Flutter Web, image Keycloak).

4. Vérifier :

   ```bash
   docker compose ps
   curl -s localhost:8080/actuator/health                            # {"status":"UP"...}
   curl -s -o /dev/null -w '%{http_code}\n' localhost/backoffice/      # 200
   curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/niveaux   # 401 : l'API exige un jeton
   ```

| URL | Service |
| --- | --- |
| `http://localhost/backoffice/` | Back-office (via Nginx) |
| `http://localhost:8080/api/v1` | API |
| `http://localhost:8080/swagger-ui.html` | Documentation interactive de l'API (profil `dev`) |
| `http://localhost:8180` | Console Keycloak (compte `KC_ADMIN` / `KC_ADMIN_PASSWORD`) |
| `http://localhost:8089/__admin/mappings` | Simulateur Fleet API (WireMock) |

**Ports déjà occupés** (autre PostgreSQL ou Keycloak sur la machine) : changer `POSTGRES_PORT`, `KEYCLOAK_PORT`,
`BACKEND_PORT`, `WIREMOCK_PORT` ou `HTTP_PORT` dans `infra/.env`. Si `KEYCLOAK_PORT` change, mettre la même
valeur dans `KC_HOSTNAME` (par exemple `http://localhost:8181`), puis reconstruire le back-office :

```bash
docker compose --profile dev up -d --build backoffice
```

L'adresse de Keycloak est intégrée au moment du build.

Arrêter : `docker compose --profile dev down`. Les données restent dans les volumes ; `down -v` les supprime.

### 3.2 Premiers pas après le démarrage

1. **Comptes** : dans la console Keycloak, realm `partenaire` → *Users*.
   - Créer un administrateur et des gestionnaires, avec un mot de passe et le rôle `ADMIN`, `GESTIONNAIRE` ou
     `SUPERVISEUR`.
   - Chauffeurs et prospecteurs : rôle `CHAUFFEUR` ou `PROSPECTEUR`, et attribut `telephone` au format
     `+225XXXXXXXXXX`. Ils se connectent par téléphone + code SMS. En local, le code n'est pas envoyé : il est
     écrit dans les logs Keycloak.

     ```bash
     docker compose logs -f keycloak | grep "SMS non envoyé"
     ```

   - Un chauffeur n'est reconnu que si son téléphone correspond à une fiche synchronisée depuis Yango. Un
     prospecteur doit être créé au préalable dans le back-office (*Prospecteurs*).
2. **Référentiel Yango** : se connecter au back-office en administrateur, page *Intégration Yango*.
   - Synchroniser les règles de travail, puis les catégories de transactions, puis les chauffeurs. Équivalent
     API : `POST /api/v1/yango/sync/REGLES_TRAVAIL`, `/CATEGORIES`, `/CHAUFFEURS?complete=true`.
   - Marquer la ou les catégories `COMMISSION_PARC` (calcul de la marge).
3. **Fidélité** : page *Niveaux*, pour vérifier les seuils et renseigner l'identifiant Yango de la règle de
   travail de chaque niveau. *Promotions* permet de créer une première règle.

### 3.3 Développer hors Docker (rechargement rapide)

Garder PostgreSQL, Keycloak et le simulateur dans Docker, et lancer le backend ou Flutter depuis l'IDE ou le
terminal :

```bash
cd infra && docker compose --profile dev up -d postgres keycloak wiremock-yango
```

**Backend** (port 8080) : sans profil précisé, le profil `dev` est actif. Ses valeurs par défaut visent
PostgreSQL sur 5432, Keycloak sur 8180 et le simulateur sur 8089 ; seul le mot de passe de la base est à
fournir.

```bash
cd backend
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
DB_PASSWORD=<POSTGRES_PASSWORD de infra/.env> mvn spring-boot:run
```

Si des ports ont été changés dans `infra/.env`, surcharger les adresses concernées : `DB_URL`,
`KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`, `YANGO_BASE_URL`. Par exemple :

```bash
DB_URL=jdbc:postgresql://localhost:5435/partenaire
```

Arrêter d'abord le conteneur `backend` s'il tourne (`docker compose stop backend`) pour libérer le port.

**Back-office web** :

```bash
cd mobile/app
flutter run -d chrome -t lib/main_backoffice.dart \
  --dart-define=API_URL=http://localhost:8080/api/v1 \
  --dart-define=OIDC_ISSUER=http://localhost:8180/realms/partenaire
```

**Application mobile** : sans `--dart-define`, elle vise la machine de développement sur les ports par défaut :
`10.0.2.2:8080` et `10.0.2.2:8180` depuis l'émulateur Android, `localhost:8080` et `localhost:8180` depuis le
simulateur iOS. Si les ports ont été changés dans `infra/.env`, ou pour un téléphone réel (adresse IP de la
machine sur le réseau local), les préciser :

```bash
cd mobile/app
flutter run -t lib/main.dart \
  --dart-define=API_URL=http://localhost:8080/api/v1 \
  --dart-define=OIDC_ISSUER=http://localhost:8180/realms/partenaire
```

L'adresse de Keycloak doit être **celle de `KC_HOSTNAME`** : c'est elle que Keycloak inscrit dans ses réponses.
Depuis l'émulateur Android, `localhost` désigne l'émulateur lui-même : y tester avec un téléphone réel, ou poser
`KC_HOSTNAME` sur l'adresse IP de la machine.

Si Keycloak est injoignable au démarrage, l'application affiche quand même l'écran de connexion, avec la cause et
l'adresse essayée.

### 3.4 Profils de configuration du backend

À l'image de VTC Manager, la configuration est répartie dans `backend/src/main/resources` :

| Fichier | Profil | Usage |
| --- | --- | --- |
| `application.yml` | tous | Configuration commune : règles métier, horaires des jobs, résilience Yango, Actuator. Fixe `dev` comme profil par défaut. |
| `application-dev.yml` | `dev` | Poste local. Valeurs par défaut pour la base, Keycloak et le simulateur Yango, clés de chiffrement de développement, SMS écrits dans les logs, logs `DEBUG`. |
| `application-prod.yml` | `prod` | Serveur. **Aucune valeur par défaut** pour la base, Keycloak, la Fleet API, le lien de paiement et les clés : une variable absente empêche le démarrage. Swagger désactivé, logs JSON, SMS par passerelle `HTTP`. |
| `application-test.yml` | `test` | Tests automatisés (`@ActiveProfiles("test")`). Base Testcontainers, WireMock, jobs planifiés désactivés, clés de test. |

Choisir le profil :

- Docker Compose : `SPRING_PROFILES_ACTIVE` dans `infra/.env` (`prod` par défaut, `dev` sur un poste local) ;
- hors Docker : variable `SPRING_PROFILES_ACTIVE`, ou rien pour `dev`.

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

# Module Keycloak (téléphone + code SMS)
cd keycloak/keycloak-otp-sms && mvn verify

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
| Exemple 6.5 des commissions (72 000 et 15 000 FCFA) | `CalculCommissionsTest` |

### 4.2 Tests manuels en local (avec le simulateur Yango)

Le simulateur ([infra/wiremock/mappings](infra/wiremock/mappings)) répond toujours avec succès : profils
chauffeurs, commandes, transactions, solde, écriture de transaction (`success`), création de profil, changement
de règle de travail.

| Parcours | Étapes |
| --- | --- |
| Synchronisation | Back-office *Intégration Yango* → synchroniser ; les chauffeurs simulés apparaissent dans *Chauffeurs*. |
| Avance (lot 1) | Donner à un utilisateur Keycloak le rôle `CHAUFFEUR` et le téléphone d'un chauffeur synchronisé, se connecter sur le mobile (code dans les logs Keycloak) puis *Demander une recharge*. Valider dans *Avances* : la recharge part par l'outbox, la dette apparaît une fois Yango confirmé. |
| Remboursement | *Chauffeurs* → fiche → encaissement en espèces ; vérifier l'échéance soldée et l'historique du chauffeur. |
| Prospection (lot 2) | Créer un prospecteur, se connecter sur le mobile avec son téléphone, saisir un dossier (photos à l'appareil, mode hors ligne possible), puis le valider dans *Inscriptions* : le profil est créé chez Yango (simulé). |
| Fidélité (lot 3) | Créer une promotion dans *Promotions* ; consulter *Ma fidélité* côté chauffeur ; valider une prime dans *Récompenses* ; modifier un niveau dans *Niveaux*. |

Les jobs (évaluation des promotions, classement des niveaux, cashback, relances…) suivent les horaires de
`application.yml` (`*-cron`). Pour les essayer sans attendre, utiliser les tests d'intégration, ou lancer le
backend hors Docker (§ 3.3) en réduisant l'horaire concerné. Par exemple, pour évaluer les promotions chaque
minute :

```bash
FIDELITE_JOBS_PROMOTIONS_CRON="0 * * * * *" mvn spring-boot:run
```

**Contrôles rapides de l'API** :

```bash
curl -s localhost:8080/actuator/health/readiness        # UP
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/promotions   # 401 sans jeton
```

Pour appeler l'API avec un jeton, se connecter au back-office et copier l'en-tête `Authorization: Bearer …`
d'une requête (outils de développement du navigateur → Réseau). Il peut ensuite être collé dans Swagger
(*Authorize*).

---

## 5. Déploiement en production

La cible décrite ici est un serveur unique (VPS Linux) avec Docker Compose, derrière un nom de domaine en HTTPS.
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
   cd /opt/partenaire
   ```

### 5.2 Configurer `infra/.env` de production

Partir de `infra/.env.example` :

```bash
cp infra/.env.example infra/.env
chmod 600 infra/.env
```

Puis renseigner les variables :

| Variable | Valeur de production |
| --- | --- |
| `POSTGRES_PASSWORD` = `DB_PASSWORD`, `KEYCLOAK_DB_PASSWORD`, `KC_ADMIN_PASSWORD` | Mots de passe forts et distincts (`openssl rand -base64 32`) |
| `KC_HOSTNAME` | `https://partenaire.exemple.ci` : adresse publique de Keycloak, inscrite dans les jetons |
| `YANGO_BASE_URL` | `https://fleet-api.yango.tech` |
| `YANGO_CLIENT_ID`, `YANGO_API_KEY`, `YANGO_PARK_ID` | Identifiants générés dans le Control room Yango → Paramètres → API (rôle « Directeur ») |
| `YANGO_MODE` | `API` ; `MANUEL` si la clé n'a pas le droit d'écrire des transactions (saisie dans le Control room) |
| `PROSPECTION_CLE_CHIFFREMENT`, `PROSPECTION_CLE_EMPREINTE` | Secrets de 32 caractères ou plus, **conservés hors du serveur** : les perdre rend les dossiers illisibles |
| `PROSPECTION_WORK_RULE_BIENVENUE`, `FIDELITE_WORK_RULE_STANDARD` | Identifiants Yango des règles de travail « bienvenue » et « standard » |
| `SMS_FOURNISSEUR`, `SMS_URL`, `SMS_JETON`, `SMS_EXPEDITEUR` | Passerelle SMS des relances (`HTTP`) |
| `NOTIFICATION_LIEN_PAIEMENT` | Lien de paiement inséré dans les relances |
| `BACKUP_GPG_PASSPHRASE` | Phrase de chiffrement des sauvegardes, **conservée hors du serveur** |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `HTTP_PORT` | `80` |

Ne jamais commiter ce fichier. Le simulateur WireMock n'est **pas** démarré en production : ne pas activer le
profil `dev`.

### 5.3 Activer HTTPS

Le fichier [infra/nginx/nginx.conf](infra/nginx/nginx.conf) écoute en HTTP. En production, terminer TLS dans
Nginx.

1. Obtenir un certificat Let's Encrypt, par exemple avec certbot en mode autonome avant le premier démarrage :

   ```bash
   apt install certbot
   certbot certonly --standalone -d partenaire.exemple.ci
   ```

2. Ajouter au service `nginx`, dans un fichier `infra/docker-compose.prod.yml` :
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
cd /opt/partenaire/infra
docker compose up -d --build                     # sans le profil dev : pas de simulateur Yango
docker compose ps
curl -s https://partenaire.exemple.ci/actuator/health
```

- Les migrations Flyway s'appliquent au démarrage du backend.
- Le realm Keycloak `partenaire` est importé au premier démarrage.
- Le back-office est construit avec `OIDC_ISSUER=${KC_HOSTNAME}/realms/partenaire`, donc avec l'adresse
  publique.

### 5.5 Configurer Keycloak en production

Console : `https://partenaire.exemple.ci/admin/`. Le chemin `/admin` n'est pas relayé par défaut : soit ajouter
`location /admin/` dans Nginx, en le limitant à des adresses IP de confiance ; soit utiliser un tunnel SSH vers le
port 8180 du serveur.

1. Realm `partenaire` → *Clients* :
   - `partenaire-backoffice` : remplacer les URI de redirection de développement (`http://localhost:*`) par
     `https://partenaire.exemple.ci/backoffice/*`, et l'origine web par `https://partenaire.exemple.ci` ;
   - `partenaire-mobile` : garder `ci.tmk.partenaire:/oauth2redirect` et retirer `http://localhost:*`.
2. *Authentication* → flux `navigateur-telephone-sms` → paramètres de l'étape OTP SMS : fournisseur `HTTP`,
   URL et jeton de la passerelle SMS, expéditeur. En mode `JOURNAL`, le code n'est pas envoyé.
3. Créer les comptes administrateur et gestionnaires (§ 3.2). Changer le mot de passe du compte d'administration
   initial, ou créer un administrateur nominatif et supprimer le compte initial.
4. Faire les premiers pas du § 3.2 : synchronisation Yango, catégorie `COMMISSION_PARC`, niveaux.

### 5.6 Vérifications après déploiement

```bash
curl -s https://partenaire.exemple.ci/actuator/health                              # UP
curl -s -o /dev/null -w '%{http_code}\n' https://partenaire.exemple.ci/api/v1/niveaux   # 401
curl -s -o /dev/null -w '%{http_code}\n' https://partenaire.exemple.ci/backoffice/      # 200
docker compose logs backend | grep -c '"level":"ERROR"'                             # 0
```

Puis, en fonctionnel :

- connexion au back-office avec un compte gestionnaire ;
- synchronisation Yango sans erreur (*Intégration Yango* : état des flux) ;
- connexion d'un chauffeur réel par SMS sur le mobile.

Commencer avec un petit montant d'avance pour valider la chaîne recharge → confirmation Yango → écriture
comptable avant d'ouvrir le service à tout le parc.

---

## 6. Application mobile : publication

L'application est un client OIDC public (PKCE) : elle ne contient aucun secret. Les adresses sont fixées à la
compilation par `--dart-define`.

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
   flutter build appbundle --release -t lib/main.dart \
     --dart-define=API_URL=https://partenaire.exemple.ci/api/v1 \
     --dart-define=OIDC_ISSUER=https://partenaire.exemple.ci/realms/partenaire
   ```

4. Publier `build/app/outputs/bundle/release/app-release.aab` dans la Play Console (piste de test interne
   d'abord). Pour une distribution directe, `flutter build apk --release …` avec les mêmes options.

**iOS** (App Store) :

```bash
cd mobile/app
flutter build ipa --release -t lib/main.dart \
  --dart-define=API_URL=https://partenaire.exemple.ci/api/v1 \
  --dart-define=OIDC_ISSUER=https://partenaire.exemple.ci/realms/partenaire
```

Puis envoyer l'archive avec Xcode ou Transporter (TestFlight d'abord). Le schéma de retour
`ci.tmk.partenaire` est déclaré dans `ios/Runner/Info.plist`.

Avant publication, tester sur un vrai téléphone :

- connexion par SMS ;
- demande d'avance ;
- saisie d'un dossier prospecteur hors ligne puis envoi.

---

## 7. Exploitation : sauvegardes, mises à jour, supervision

**Sauvegardes chiffrées.** Ce sont des sauvegardes quotidiennes des bases `partenaire` et `keycloak` (gzip +
GPG AES-256), conservées 30 jours dans le volume `sauvegardes`. Ajouter au `crontab` du serveur :

```cron
0 3 * * * cd /opt/partenaire/infra && docker compose --profile sauvegarde run --rm sauvegarde
```

Copier régulièrement ces fichiers **hors du serveur** (stockage objet, autre machine). Les fichiers de
prospection (volume `documents`) sont déjà chiffrés : les sauvegarder aussi.

**Restauration** (à tester chaque mois sur une machine de test) :

```bash
gpg -d partenaire-AAAAMMJJTHHMMSSZ.sql.gz.gpg | gunzip | \
  docker compose exec -T postgres psql -U partenaire -d partenaire
```

**Mise à jour** :

```bash
cd /opt/partenaire && git pull
cd infra && docker compose --profile sauvegarde run --rm sauvegarde   # sauvegarde avant mise à jour
docker compose up -d --build
```

Les migrations Flyway sont appliquées automatiquement ; elles ne sont jamais modifiées après livraison (une
correction se fait par une nouvelle migration). Pour revenir en arrière :

1. `git checkout <version précédente>` puis `docker compose up -d --build` ;
2. si une migration incompatible a été appliquée, restaurer la sauvegarde prise avant la mise à jour.

**Supervision** :

- Santé : `/actuator/health/readiness` et `/actuator/health/liveness` (les seules routes Actuator publiques).
- Métriques Prometheus : `/actuator/prometheus` sur le port 8080 du backend (non relayé par Nginx), avec un
  jeton du rôle `ADMIN`.
- Logs JSON (Logstash) : `docker compose logs -f backend`.
- Alertes métier (échecs Yango, saisies manuelles, récompenses à valider) : page *Alertes* du back-office.
- Contrôle comptable : le job nocturne compare `solde_chauffeur` au journal ; tout écart déclenche une alerte.

---

## 8. Dépannage

| Symptôme | Cause et solution |
| --- | --- |
| `Bind for 0.0.0.0:5432 failed: port is already allocated` | Un autre service occupe le port : changer `POSTGRES_PORT` (ou `KEYCLOAK_PORT`…) dans `infra/.env`. |
| Backend : `password authentication failed for user "partenaire"` | `DB_PASSWORD` différent de `POSTGRES_PASSWORD`, ou volume `pgdata` créé avec d'anciens mots de passe. Aligner `.env`, ou mettre à jour le rôle : `docker compose exec postgres psql -U partenaire -c "ALTER ROLE partenaire PASSWORD '…'"`. |
| Back-office : « Service de connexion injoignable (http://…) » | L'image a été construite avec une autre adresse de Keycloak que `KC_HOSTNAME` (par exemple après un changement de `KEYCLOAK_PORT`) : `docker compose --profile dev up -d --build backoffice`. |
| Connexion refusée au back-office (erreur d'émetteur, `iss`) | `KC_HOSTNAME` ne correspond pas à l'adresse utilisée dans le navigateur ; corriger puis reconstruire `backoffice` et redémarrer `backend`. |
| « Connexion refusée par le service d'authentification : invalid_scope » | Le client Keycloak n'autorise pas un scope demandé. Le back-office ne demande que `openid profile` ; le mobile ajoute `offline_access`, qui doit rester un scope optionnel du client `partenaire-mobile`. |
| Application mobile : écran de connexion avec « Service de connexion injoignable » | Mauvaise adresse ou mauvais port : relancer avec `--dart-define=OIDC_ISSUER=…` et `API_URL=…` (§ 3.3). |
| Code SMS jamais reçu | Fournisseur `JOURNAL` : le code est dans `docker compose logs keycloak`. En production, configurer le fournisseur `HTTP` (§ 5.5). |
| « Aucun chauffeur du parc ne correspond à ce compte » | Le téléphone Keycloak (`+225…`) ne correspond à aucune fiche synchronisée : relancer la synchronisation des chauffeurs ou corriger l'attribut `telephone`. |
| Opérations Yango en `SAISIE_MANUELLE` | `YANGO_MODE=MANUEL`, ou clé API sans droit d'écriture : faire l'opération dans le Control room puis la confirmer dans *Intégration Yango*. |
| `mvn verify` échoue sur JaCoCo | Java plus récent que 21 : `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`. |
| Tests d'intégration : `Could not find a valid Docker environment` | Docker n'est pas démarré (Testcontainers). |
