# ADR 0021 — Synchronisation Yango au démarrage, copie locale des véhicules du parc

- Statut : accepté — 27 novembre 2026.

## Contexte
Les listes de chauffeurs et de véhicules doivent être à jour dès le démarrage du backend, sans attendre les jobs
(chauffeurs : incrémental toutes les 15 minutes, complet à 1 h). Les véhicules du parc n'étaient pas conservés :
seul le véhicule lié à chaque chauffeur l'était (table `vehicule`), et la recherche par plaque interrogeait Yango.

## Décisions
- **Au démarrage** (`SynchronisationAuDemarrage`, à `ApplicationReadyEvent`), dans un fil virtuel à part :
  référentiel (règles de travail, catégories), chauffeurs en synchronisation **complète** (avec leur véhicule), puis
  véhicules du parc. Le démarrage n'attend pas Yango ; une Fleet API injoignable est journalisée sans bloquer.
- Les trois passent par les jobs de `YangoScheduler` et leurs verrous ShedLock : deux instances qui démarrent
  ensemble, ou un job déjà en cours, ne synchronisent pas en double.
- **Véhicules du parc** (`SynchroniserVehiculesUseCase`, table `vehicule_parc`, V18) : `cars/list` sans recherche,
  page par page (`yango.synchronisation.taille-page-vehicules`, 500) ; chaque véhicule est inséré ou mis à jour
  (plaque normalisée, marque, modèle, année, couleur, statut). Après une lecture complète, les véhicules non revus
  (retirés du parc chez Yango) sont supprimés ; une lecture interrompue ne retire rien. Job nocturne
  `yango.jobs.vehicules-cron` (1 h 15), état dans `sync_etat` (flux `VEHICULES`).
- Désactivable par `yango.synchronisation.au-demarrage` (`YANGO_SYNC_AU_DEMARRAGE`) ; inactif avec tous les jobs
  (`app.jobs.enabled: false`, profil `test`).

## Conséquences
- Chaque redémarrage coûte une lecture complète des profils et du parc : quelques requêtes par tranche de 500,
  dans le plafond de débit de la Fleet API (`resilience4j.ratelimiter.yango`).
- Le changement de véhicule cherche toujours la plaque chez Yango (donnée la plus fraîche) ; `vehicule_parc` sert
  aux listes et pourra servir de repli.
