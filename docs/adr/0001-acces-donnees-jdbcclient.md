# ADR 0001 — Accès aux données par `JdbcClient` (SQL explicite) plutôt que JPA

- Statut : accepté — 9 novembre 2026 (lot 0)

## Contexte
Le cahier impose des opérations d'argent transactionnelles, des upserts rejouables (`ON CONFLICT`), des
verrous par chauffeur (`SELECT … FOR UPDATE`), un journal en insertion seule et des migrations Flyway
uniquement (jamais `ddl-auto`).

## Décision
Spring `JdbcClient` avec SQL écrit à la main, records Java comme modèles. Pas d'ORM.

## Conséquences
- Chaque requête est lisible et vérifiable ; aucun `UPDATE` implicite (cache de 1er niveau, dirty checking).
- Un peu plus de code de mapping, regroupé dans des classes `*Repository` internes aux modules.
