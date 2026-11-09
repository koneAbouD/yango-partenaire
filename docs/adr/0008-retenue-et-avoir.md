# ADR 0008 — Retenue automatique, excédent et crédit réservé

- Statut : accepté — 9 novembre 2026 (lot 1)

## Décisions
- **Crédit disponible** = plafond − encours (compte 411) − « en attente » (avances demandées ou validées dont
  la recharge n'est pas confirmée). Calculé sous `SELECT … FOR UPDATE` de `solde_chauffeur`.
- La dette (échéances + écriture 411/512-YANGO) n'est créée qu'au `success` de la recharge ; un `fail` libère
  l'« en attente » et alerte les gestionnaires.
- **Retenue** : une échéance est due à sa date (`credit.retenue.anticipation`, 0 par défaut). Une seule retenue
  en cours par chauffeur (index unique partiel). Le montant est recalculé sous verrou juste avant la
  planification pour tenir compte d'un paiement en espèces survenu entre-temps.
- Si une retenue réussie dépasse malgré tout la dette restante (paiement simultané), l'argent est déjà prélevé :
  l'excédent reste en **avoir** (encours négatif) et une alerte `AVOIR_CHAUFFEUR` est émise. Un paiement en
  espèces supérieur à la dette est refusé (`TROP_PERCU`).
- Statut de l'avance après encaissement : `SOLDEE` si toutes les échéances le sont ; sinon `CONTENTIEUX`
  conservé, `EN_RETARD` tant qu'une échéance est en retard, `PARTIELLEMENT_REMBOURSEE` sinon.
- Frais de service et pénalités : non implémentés (désactivés par défaut, section 11).
