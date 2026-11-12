# ADR 0010 — Architecture hexagonale (backend et mobile), à l'image de VTC Manager

- Statut : accepté — 12 novembre 2026. Remplace l'organisation par modules Spring Modulith (section 7 du
  cahier, ADR 0002) ; complète l'ADR 0009.

## Contexte
Le partenaire maintient aussi VTC Manager, organisé en couches hexagonales. Aligner les deux projets
facilite la reprise du code par la même équipe.

## Décisions — backend
- Découpage par couche : `application` (`domain`, `exception`, `ports`, `usecases`, `services`),
  `infrastructure` (adaptateurs sortants, configuration, jobs), `interfaces/rest` (adaptateurs entrants).
- Cas d'usage = classes Java simples, un par action, câblés par `@Bean` dans `UseCaseBeanConfiguration`.
  `@Transactional` reste autorisé sur leurs méthodes (comme dans VTC Manager).
- Domaine en records sans Spring ; les règles pures y vivent (crédit disponible, FIFO, échéancier, paliers de
  relance, jetons d'idempotence, rendu des gabarits) et sont testées unitairement.
- Ports explicites pour la persistance, Yango, les fournisseurs de messages, la publication d'événements et les
  transactions courtes (`ExecuteurTransactionnel`), ce qui permet des tests unitaires avec faux adaptateurs.
- Contrôleurs avec DTO `request`/`response` et mappers : le JSON exposé est inchangé pour l'application mobile.
- **Écarts assumés avec VTC Manager** : JdbcClient au lieu de JPA (ADR 0001, verrous et upserts explicites),
  records au lieu de Lombok, mappers écrits à la main au lieu de MapStruct.
- **Spring Modulith** : la vérification de modules (un module = un paquet de premier niveau) est incompatible avec
  un découpage par couche ; elle est remplacée par `ArchitectureHexagonaleTest` (ArchUnit). Le registre JDBC des
  événements de Spring Modulith est conservé (`@ApplicationModuleListener`, livraison durable et rejouée).

## Décisions — mobile
- `lib/core` + `lib/features/<f>/{data,domain,presentation}` ; repositories en `Either<Failure, T>` (fpdart),
  datasources sur un `ApiClient` commun qui convertit les erreurs RFC 7807.
- Le paquet partagé `mobile/packages/api_client` est supprimé : mobile et back-office sont deux cibles du même
  projet, les modèles vivent dans la couche `data` de chaque fonctionnalité.

## Conséquences
- Ajouter une fonctionnalité suit toujours le même chemin (domaine → port → cas d'usage → adaptateur → contrôleur).
- Les règles d'architecture sont vérifiées à chaque build ; une dépendance d'`application` vers un adaptateur
  fait échouer la CI.
