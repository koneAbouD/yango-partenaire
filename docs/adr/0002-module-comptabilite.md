# ADR 0002 — Module `comptabilite` distinct pour le journal et la projection `solde_chauffeur`

- Statut : remplacé par l'ADR 0010 (le journal vit désormais dans `application/services/JournalComptableService`) — 9 novembre 2026 (lot 0)

## Contexte
La section 7 liste les modules `chauffeur`, `credit`, `fidelite`, `promotion`, `prospection`, `paiement`,
`notification`, `reporting`, `yango`. Le journal comptable (section 4.5) est utilisé par `credit`, `promotion`
(623), `prospection` (622) et `paiement`, et il est livré dès le lot 0.

## Décision
Créer un module `comptabilite` exposant `JournalComptable`. Toute écriture sur un compte `411-<chauffeur>` met
à jour `solde_chauffeur.encours` dans la même transaction SQL. Une opération (`type_operation`,
`ref_operation`) ne peut être comptabilisée qu'une fois (contrainte unique sur `piece_comptable`).

`solde_chauffeur` n'a pas de clé étrangère vers `chauffeur` pour ne pas coupler les deux modules au niveau
du schéma ; `en_attente` sera alimenté par `credit` au lot 1.

## Conséquences
- Les modules métier n'écrivent jamais directement dans `ecriture_journal`.
- Le contrôle nocturne (04:00) compare la projection à la somme du journal et publie `EcartsSoldeDetectes`.
