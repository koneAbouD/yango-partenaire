# ADR 0030 — Affecter ou changer le véhicule d'un chauffeur depuis le back-office

- Statut : accepté — 29 novembre 2026. Complète les ADR 0016 (changement par le chauffeur), 0018 (alertes),
  0022 (recherche par plaque) et 0023 (véhicules du back-office).

## Contexte
La gestion doit pouvoir lier un véhicule du parc à un chauffeur qui n'en a pas, ou changer le sien, depuis la
fiche chauffeur du back-office, sans passer par le Control room de Yango. Jusqu'ici, seul le chauffeur (ou son
prospecteur) pouvait le faire, et la gestion seulement en créant un nouveau véhicule (ADR 0023).

## Décisions

### API
- `GET /api/v1/chauffeurs/{id}/vehicule` (ADMIN, GESTIONNAIRE) : véhicule lié, `204` s'il n'en a pas.
- `PUT /api/v1/chauffeurs/{id}/vehicule` (ADMIN, GESTIONNAIRE), corps `{ "immatriculation": "…" }` : même règle
  que le chauffeur (`ChangerVehiculeUseCase.affecter`) — plaque contrôlée (ADR 0020), véhicule retrouvé dans la
  copie du parc puis chez Yango (ADR 0022), tout statut accepté, véhicule partageable.
- Le choix se fait par la plaque plutôt que par l'identifiant Yango : un seul chemin de recherche et de contrôle
  pour le chauffeur et la gestion ; la liste du back-office montre de toute façon la plaque normalisée.

### Appel Yango direct, pas d'outbox
Comme l'ADR 0016 : aucun argent n'est en jeu, `car-bindings` (DELETE puis PUT) est idempotent, et le gestionnaire
attend la réponse. Appels hors transaction ; si la liaison échoue après le détachement, l'ancien véhicule est
relié aussitôt. La convention « outbox » de CLAUDE.md vise les opérations d'argent ; un changement de véhicule
passé par l'outbox laisserait la fiche dans un état incertain sans bénéfice de sécurité.

### Historique, audit, notification
- Nouvelle origine `GESTION` dans `changement_vehicule` (migration V22) ; `APPLICATION` reste celle du chauffeur et
  de son prospecteur. Un véhicule créé au back-office et lié à un chauffeur (ADR 0023) passe désormais aussi en
  `GESTION`.
- Audit `CHANGEMENT_VEHICULE`, avec l'identifiant du gestionnaire.
- Le chauffeur reçoit `VEHICULE_AFFECTE` (« Votre gestionnaire a lié votre compte au véhicule … ») au lieu de
  `VEHICULE_CHANGE`, dont le « si ce n'est pas vous » n'a pas de sens ici. Les chauffeurs qui partageaient le
  véhicule sont prévenus comme d'habitude (`VEHICULE_PRIS`).
- Erreurs propres à la gestion : `DEJA_SON_VEHICULE` ; `PROFIL_YANGO_ABSENT`, `CHANGEMENT_VEHICULE_MANUEL` et
  `CHANGEMENT_VEHICULE_REFUSE` gardent leur code, avec un message adressé au gestionnaire (motif Yango compris).

### Back-office
Fiche chauffeur : le véhicule actuel s'affiche ; le bouton « Affecter un véhicule » (ou « Changer de véhicule »)
ouvre une recherche dans la copie du parc (`GET /api/v1/vehicules?q=`) ; le choix d'un véhicule demande une
confirmation qui rappelle l'ancien véhicule et les chauffeurs qui le partagent déjà.

## Conséquences
- Pas de retrait sans remplacement depuis le back-office : il se fait dans le Control room, et la synchronisation
  le reporte (`VEHICULE_RETIRE`, origine `YANGO`).
