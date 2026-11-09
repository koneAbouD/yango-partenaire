# CLAUDE.md — Application Partenaire Yango

Spécification de référence : [docs/cahier_des_charges_v2.md](docs/cahier_des_charges_v2.md). Décisions : [docs/adr/](docs/adr/).

## État d'avancement

| Lot | Contenu | État |
| --- | --- | --- |
| 0 — Socle | Dépôt, CI, Docker Compose, Keycloak + OTP SMS, module `yango` (client, outbox, WireMock, sync chauffeurs, règles de travail, catégories), journal comptable | **Livré** |
| 1 — Dettes | Avances, recharge API, retenue, remboursements, relances, sync commandes/transactions, `activite_journaliere`, app chauffeur, back-office de base | **Livré** (mobile money : lot 4) |
| 2 — Prospection | | À faire |
| 3 — Fidélisation | | À faire |
| 4 — Paiements et pilotage | | À faire |

Ne pas commencer un lot avant que les critères du précédent passent (section 14).

## Commandes

Le projet cible **Java 21** (JaCoCo refuse un JDK plus récent) :

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # macOS
cd backend && mvn verify                            # tests unitaires + intégration + architecture + couverture
cd backend && mvn test -Dtest=OutboxYangoIT         # un seul test
cd keycloak/keycloak-otp-sms && mvn verify          # authenticator Keycloak
cd mobile/packages/api_client && dart test                # client API Dart
cd mobile/app && flutter analyze && flutter test             # application Flutter
cd infra && cp .env.example .env && docker compose --profile dev up -d --build   # tout l'environnement
```

Docker doit tourner pour les tests d'intégration (Testcontainers PostgreSQL 16).

URLs locales : back-office `http://localhost/backoffice/`, API `http://localhost:8080/api/v1`,
Swagger `http://localhost:8080/swagger-ui.html`,
Keycloak `http://localhost:8180` (realm `partenaire`), simulateur Yango `http://localhost:8089`.

## Structure

- `backend/` — Spring Boot 3.5, Java 21, Spring Modulith 1.4. Paquet racine `ci.tmk.partenaire` :
  - `commun` (module ouvert) : `ExceptionMetier`, erreurs RFC 7807, audit, sécurité (rôles Keycloak), horloge, ShedLock ;
  - `yango` : `YangoFleetClient` (HTTP + repli manuel), outbox `OperationYangoService`, `SyncEtatService`, référentiels ;
  - `chauffeur` : synchronisation des profils Yango, événement `ChauffeurLicencie` ;
  - `comptabilite` : `JournalComptable` (partie double, immuable) et projection `solde_chauffeur` (verrou par chauffeur) ;
  - `credit` : avances (`StatutAvance`, table de transitions), échéancier, encaissements FIFO, retenue automatique,
    suivi des échéances (retards, relances, contentieux), indicateurs ;
  - `notification` : file d'envoi (push, SMS, WhatsApp), gabarits en base, alertes du back-office ;
  - `activite` : commandes et transactions Yango brutes, `activite_journaliere` ;
  - `fidelite` : paramètres des niveaux (plafond, délai, versements, validation auto).
  - Dans chaque module, seul le paquet de base est l'API ; `internal` et `web` sont privés (vérifié par `ArchitectureTest`).
- `backend/src/main/resources/db/migration` — Flyway uniquement.
- `keycloak/` — realm exporté (`realm/partenaire-realm.json`) et module `keycloak-otp-sms`.
- `infra/` — Docker Compose, Nginx, sauvegardes chiffrées, simulateur WireMock de la Fleet API.
- `mobile/app` — Flutter, deux cibles : `lib/main.dart` (mobile) et `lib/main_backoffice.dart` (web) ;
  `mobile/packages/api_client` — client Dio typé, aligné sur `docs/openapi.json` (régénéré par `OpenApiExportIT`).
- `docs/` — cahier, ADR.

## Conventions

- Identifiants métier en français cohérents avec le cahier (`avance`, `remboursement`, `echeance`…) ; code technique en anglais accepté.
- Montants XOF en `long` / `BIGINT`, jamais de décimales. Conversion vers Yango uniquement dans `MontantYango`.
- Dates `timestamptz` ; fuseau métier `Africa/Abidjan` (`HorlogeConfig.FUSEAU_METIER`), injecter `Clock` plutôt qu'appeler `Instant.now()`.
- Aucune valeur métier en dur : plafonds, délais, seuils, barèmes, horaires de jobs en base ou dans `application.yml`.
- Accès aux données : `JdbcClient` + SQL explicite (ADR 0001). Pas de JPA.
- Argent : transactionnel et idempotent. Un appel Yango ne se fait **jamais** dans une transaction SQL ouverte :
  planifier via l'outbox, réagir à `OperationYangoTerminee` (succès ⇒ écriture comptable ; échec ⇒ rien).
- Corrections comptables : `JournalComptable.contrePasser`, jamais d'`UPDATE`/`DELETE` (trigger).
- Communication inter-modules par événements ou par l'API publique du module.
- Tests : jamais la vraie Fleet API ; stubs WireMock (`support/StubsYango`) issus des schémas documentés.
  Base `TestIntegration` (PostgreSQL Testcontainers + WireMock). Couverture ≥ 80 % sur `yango`, `credit`, `promotion`, `prospection`.
- Erreurs API : `ExceptionMetier(code, message)` → `application/problem+json`, messages en français.
- Changement d'API : relancer `mvn verify` (met à jour `docs/openapi.json`) puis aligner `api_client`.
- Le chauffeur connecté est identifié par le claim `telephone` du jeton (`ChauffeurConnecte`).
- Tests d'intégration : le journal n'est jamais vidé entre tests ; utiliser des comptes (caisse…) propres à chaque test.
- En cas d'ambiguïté : option la plus simple et la plus sûre pour l'argent, consignée dans `docs/adr/`.
- Commits petits et explicites ; une PR par lot avec la checklist de la section 14.
