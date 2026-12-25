# ADR 0036 — Arrêt de la retenue automatique sur le solde Yango

- Statut : accepté — 25 décembre 2026. Suspend la partie « Retenue » de l'ADR 0008 et la section 4.2 du cahier.

## Décisions
- `credit.retenue.active: false` dans `application.yml` : aucun prélèvement n'est planifié, quelle que soit
  l'autorisation enregistrée pour le chauffeur (`retenue_autorisee`, conservée telle quelle en base).
- La situation du chauffeur (`retenueAutomatiqueActive`) et les relances n'annoncent plus de retenue.
- Application du chauffeur : plus de mention sur l'accueil, la demande de recharge et l'écran Rembourser.
  Back-office : plus d'interrupteur dans les paramètres de crédit, ni d'indicateur sur la fiche et le tableau de bord.
- Conservés : le code de la retenue, l'historique des remboursements `RETENUE_YANGO` et le traitement du résultat
  des opérations déjà planifiées, pour que la comptabilité suive un prélèvement parti avant l'arrêt.

## Conséquences
- Les avances se remboursent en espèces auprès du gestionnaire, en attendant le mobile money (lot 4).
- L'API est inchangée : `PATCH /chauffeurs/{id}/credit` exige toujours `retenueAutorisee` ; le back-office renvoie
  la valeur existante.
- Reprise : remettre `active: true` et rétablir les mentions, pour que le chauffeur en soit informé.
