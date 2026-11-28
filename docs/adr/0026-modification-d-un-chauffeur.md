# ADR 0026 — Modification d'un chauffeur : prospecteur dans un délai, gestion sans délai

- Statut : accepté — 28 novembre 2026. Complète les ADR 0019 (dossier), 0023 (ajout par la gestion), 0024 et 0025.

## Contexte
Une erreur de saisie (nom mal orthographié, chiffre du téléphone, date du permis) doit pouvoir se corriger. Le
prospecteur doit pouvoir rattraper sa propre saisie, mais pas réécrire l'identité d'un chauffeur après coup ; la
gestion doit pouvoir corriger tout chauffeur du parc, dans les limites de ce que la Fleet API accepte.

## Décisions

### Ce qui se modifie
- Prénom, nom, téléphone, numéro et pays du permis, dates de délivrance et d'expiration, date de naissance, date
  de début de conduite (`ModificationChauffeur`). Un champ absent ou vide reste **inchangé** ; une valeur identique
  à l'actuelle est ignorée (rien n'est renvoyé à Yango).
- Ne se modifient pas ici : la règle de travail (niveaux, outbox `CHANGEMENT_REGLE`), le statut Yango, le solde,
  le véhicule (ADR 0016, 0024).

### Qui, quand
- **Prospecteur** : ses seuls dossiers (`PATCH /api/v1/prospecteurs/me/chauffeurs/{inscription}`). Le délai
  `prospection.delai-modification` (15 minutes) court à partir de la **création du profil chez Yango**
  (`profil_cree_le`) : avant, rien n'est encore chez Yango et le dossier lui reste modifiable, quelle que soit son
  ancienneté (sauf pendant l'envoi du profil) ; après le délai : `422 DELAI_MODIFICATION_DEPASSE`. Le profil
  expose `modifiable`, `modifiableJusqua` (fin du délai, une fois le profil créé) et `delaiModificationMinutes`.
- **Gestion** (ADMIN, GESTIONNAIRE), sans délai : un dossier (`PATCH /api/v1/prospects/{id}`) ou la fiche de tout
  chauffeur du parc (`PATCH /api/v1/chauffeurs/{id}`). Une fiche créée par un dossier se modifie par ce dossier
  (l'identité chiffrée reste à jour) ; un chauffeur importé de Yango, par sa seule fiche.

### Selon l'état du dossier
| Statut | Effet |
| --- | --- |
| `SOUMISE`, `ECHEC_CREATION` | Base seule : la création du profil (ou sa relance) reprend les nouvelles valeurs, lues à l'envoi. |
| `VALIDEE`, `CREATION_EN_COURS` | Refus `CREATION_EN_COURS` : on ne change pas un profil pendant son envoi. |
| `CREEE` | Yango d'abord, puis la base (dossier et fiche). |
| `REJETEE`, `REJETEE_DOUBLON`, `FRAUDE` | Refus `DOSSIER_CLOS`. |

### Contraintes de la Fleet API
- `PUT /v2/parks/contractors/driver-profile` n'accepte que le profil complet : `GET` puis `PUT` du même corps, où
  seuls les champs modifiés sont remplacés (`person.full_name`, `person.contact_info.phone`,
  `person.driver_license.*`, `person.driver_license_experience.total_since_date`). Compte, règle de travail,
  statut et champs que l'application ne gère pas repartent tels que Yango les a donnés. Le `PUT` est idempotent :
  rejouable sans jeton.
- Contrôlé avant l'appel, pour un refus clair : téléphone ivoirien normalisé (`+225…`), permis en lettres et
  chiffres, pays à trois lettres, permis non expiré et expirant après sa délivrance, délivrance et début de
  conduite pas dans le futur, naissance avant la délivrance ; téléphone ou permis déjà portés par un autre
  chauffeur du parc (`DOUBLON_PARC`) ou un autre dossier vivant (`DOUBLON_INSCRIPTION`). Une date inconnue
  localement (chauffeur importé) n'est pas contrôlée : Yango tranche.
- Refus de Yango : `MODIFICATION_REFUSEE` avec son message ; panne : `YANGO_INDISPONIBLE` ; mode manuel :
  `MODIFICATION_MANUELLE` (à faire dans le Control room). Dans tous ces cas, rien ne change en base.
- Appel **direct**, hors transaction, comme l'ajout d'un véhicule (ADR 0023) : pas d'argent en jeu et
  l'utilisateur attend la réponse. La base n'est écrite qu'après le succès ; un dossier qui a changé de statut
  entre-temps fait échouer l'écriture (`DOSSIER_MODIFIE`), la modification se refait.

### Traçabilité
- Audit `CHAUFFEUR_MODIFIE` (`inscription:<id>` ou `chauffeur:<id>`) : champs modifiés, noms, téléphone masqué,
  et si Yango a été appelé ; jamais le numéro de permis ni le téléphone en clair.

## Conséquences
- Un nouveau téléphone devient l'identifiant de connexion du chauffeur (ADR 0015) : il se reconnecte avec ce
  numéro ; l'ancien ne correspond plus à aucun chauffeur.
- La synchronisation des chauffeurs peut, si elle a lu Yango juste avant le `PUT`, remettre une fois l'ancienne
  valeur sur la fiche ; la synchronisation suivante la corrige (Yango fait foi).
- Une relance de création après `ECHEC_CREATION` garde son jeton d'idempotence : si Yango avait en fait créé le
  profil au premier envoi, il le renvoie tel quel ; la correction se refait alors sur le profil créé.
