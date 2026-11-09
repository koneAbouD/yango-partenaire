# ADR 0007 — Notifications, relances et fournisseurs

- Statut : accepté — 9 novembre 2026 (lot 1)

## Décisions
- Les modules déposent leurs notifications dans la table `notification` **dans leur transaction** ; un job les
  envoie (tentatives à 1 min, 5 min, 30 min, 2 h puis `ECHEC`). Les alertes du back-office (canal
  `BACKOFFICE`) sont seulement stockées et lues dans l'écran « Alertes ».
- Gabarits en base (`gabarit_message`, par code et canal), variables `{montant}`, `{date}`, etc. ; montants
  au format « 12 500 », dates en heure d'Abidjan.
- Relances (section 4.4) : pour chaque échéance ouverte, **seul le palier le plus élevé atteint** est envoyé,
  une seule fois (`relance` : clé échéance + palier). Après une interruption de service, un chauffeur ne reçoit
  donc pas J-1, J et J+3 d'un coup.
- Passage en retard dès que la date d'échéance est dépassée ; blocage des nouvelles avances après
  `credit.jours-retard-blocage` jours (3 par défaut).
- Contentieux : proposé à J+15 (alerte administrateur), automatique à J+30 ou au passage `fired`.
- Fournisseurs : SMS via une passerelle HTTP générique (`notification.sms.fournisseur=HTTP`) ou journal en
  développement ; **push FCM et WhatsApp Business sont journalisés** en attendant les comptes (le jeton push
  de l'appareil est déjà enregistré par `POST /notifications/appareils`). Le fournisseur SMS reste à choisir.
