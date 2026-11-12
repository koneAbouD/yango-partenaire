# ADR 0011 — Prospection : données personnelles, création du profil Yango, commissions

- Statut : accepté — 12 novembre 2026 (lot 2)

## Données personnelles (section 6.6, loi 2013-450)
- Téléphone, numéro de permis et numéro de pièce sont stockés **chiffrés** (AES-256-GCM) et accompagnés d'une
  **empreinte HMAC-SHA256** (clé distincte) qui sert à l'unicité ; seuls le téléphone masqué, le nom et les
  dates du permis restent lisibles. Les clés viennent de l'environnement (`PROSPECTION_CLE_*`) et ne doivent
  plus changer après la mise en service.
- L'unicité porte sur les dossiers « vivants » (index uniques partiels) : un dossier rejeté n'empêche pas une
  nouvelle tentative.
- La consultation des données en clair et des photos par un valideur est tracée dans `audit_log`.
- Les photos sont chiffrées avant écriture sur un **volume** (`StockageDocuments`). Les images MinIO n'étant
  plus distribuées librement (ADR 0005), l'adaptateur S3 est reporté : il remplacera l'adaptateur fichier sans
  changement de l'application.

## Doublons
- À la saisie : refus si une empreinte correspond à un dossier vivant, ou si le téléphone ou le permis normalisé
  correspond à un chauffeur du parc. Nouveau contrôle contre le parc à la validation.
- La règle de réactivation (chauffeur sorti du parc depuis plus de 90 jours) n'est pas automatisée : un
  chauffeur déjà connu du parc est toujours un doublon ; un administrateur peut traiter le cas à la main.
- Yango ne documente pas de code d'erreur « doublon » à la création de profil : un refus dont le message évoque
  un profil existant (`exist`, `already`, `duplicate`…) passe le dossier en `REJETEE_DOUBLON`, tout autre refus
  en `ECHEC_CREATION` (relançable depuis l'écran « intégration Yango »).

## Création du profil Yango
- Passe par l'outbox (`CREATION_PROFIL`, jeton `inscription-<uuid>`) ; la charge utile ne contient que
  l'identifiant de l'inscription, les données sont déchiffrées au moment de l'envoi.
- Le profil reçoit la règle de travail « bienvenue » configurée ; le retour à la règle standard après 30 jours
  relève de l'offre de bienvenue (lot 3).
- Si la synchronisation importe le chauffeur avant la réponse, la fiche existante est rattachée au prospecteur.

## Commissions (section 6.3 à 6.5)
- Calcul pur dans `CalculCommissions`, vérifié sur l'exemple 6.5 (72 000 FCFA de primes, 15 000 FCFA/mois de
  récurrent).
- Activation et rétention : le seuil doit être atteint dans le délai compté à partir du jour de création du
  profil (inclus) ; la prime est attribuée le mois où il est atteint, une seule fois (index unique).
- Bonus de palier : majoration des primes d'activation et de rétention du mois, selon le nombre d'activations du
  mois, avec le barème en vigueur en fin de mois. Chaque chauffeur est sinon calculé avec le barème en vigueur à
  la date de son inscription.
- Commission récurrente : les `mois_recurrents` mois **suivant** le mois de création du profil, sur la marge
  réelle (`activite_journaliere`), pour les chauffeurs activés, pondérée par le coefficient qualité (part des
  chauffeurs apportés ayant une échéance en retard : < 10 % → 1 ; 10 à 20 % inclus → 0,8 ; au-delà → 0,5).
- Reprise : les commissions positives d'un chauffeur déclaré frauduleux sont reprises (lignes négatives) au
  premier relevé calculé ensuite. Un relevé dont le total est négatif n'est pas payé.
- Relevés : recalculables tant qu'ils sont `CALCULE` ; `VALIDE` et `PAYE` sont figés. Le paiement passe une
  écriture 622-PROSPECTION / caisse ou mobile money. La compensation avec une dette (prospecteur aussi chauffeur)
  n'est pas automatisée.

## Application mobile
- Les dossiers saisis hors ligne sont conservés dans le stockage sécurisé du système (Keychain / Keystore) ;
  les photos, trop volumineuses pour ce stockage, restent dans le répertoire privé de l'application et sont
  supprimées dès l'envoi. Un chiffrement applicatif de ces fichiers reste à ajouter.
- L'import depuis la galerie n'est pas proposé : seule la prise de vue est possible, avec la position du
  téléphone au moment de la photo.
