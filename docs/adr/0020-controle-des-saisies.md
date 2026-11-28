# ADR 0020 — Contrôle des saisies

- Statut : accepté — 27 novembre 2026.

## Contexte
Les formulaires acceptaient n'importe quel texte : chiffres dans un nom, symboles dans une plaque, balises dans un
motif affiché au back-office, caractères invisibles ou d'inversion de sens d'écriture, montants démesurés. Le métier
demande de refuser la saisie fantaisiste partout, en commençant par les plaques d'immatriculation.

## Décisions

### Trois barrières
1. **Application** (`lib/core/utils/saisies.dart`) : des filtres empêchent de taper un caractère interdit (lettres
   seulement dans un nom, chiffres dans un montant, alphanumérique dans une plaque…), avec une longueur maximale ;
   des validateurs expliquent ce qui ne va pas avant tout envoi.
2. **API, à la lecture du JSON** (`SaisieJacksonConfig`) : toute chaîne est nettoyée (`Saisies.nettoyer`) — forme
   Unicode composée, caractères de contrôle et invisibles retirés, espaces répétés réduits, blancs de bord ôtés.
   Les mots de passe passent tels quels.
3. **API, à la validation** : chaque champ texte des requêtes porte `@Size` et `@Pattern` (expressions de
   `Saisies`, domaine), les montants un maximum. Un refus renvoie `400 SAISIE_INVALIDE` avec le champ et la raison
   en français ; un JSON illisible, `400 REQUETE_ILLISIBLE`. Les règles métier (téléphone ivoirien, plaque) restent
   dans le domaine et renvoient `422`.

### Règles principales
| Champ | Règle |
| --- | --- |
| Nom, prénom | lettres (accents), espaces, apostrophes, tirets, points ; 60 caractères |
| Libellé, nom de prospecteur | lettres, chiffres, ponctuation courante ; 80 caractères |
| N° de permis, de pièce | lettres, chiffres, espaces, `.` `/` `-` ; 3 à 30 caractères (majuscules à la saisie) |
| Marque, modèle | lettres, chiffres, espaces, `.` `'` `+` `-` ; 40 caractères |
| Plaque | voir ci-dessous |
| Référence de paiement | lettres, chiffres, `.` `_` `/` `:` `#` `-` ; 60 caractères |
| Code (promotion, parrainage) | lettres, chiffres, `_` `-` ; 40 caractères |
| Motif | 500 caractères, sans chevrons |
| Montant | entier positif, 10 000 000 FCFA au plus |

### Plaques d'immatriculation (`Immatriculations.valide`)
Saisies et enregistrées sans espaces ni ponctuation, en majuscules (`AB-123-AB-01` → `AB123AB01`). Formats admis :
- actuel : `AB-123-AB-01` (2 lettres, 3 chiffres, 2 lettres, 2 chiffres) ;
- provisoire : `123456 WW CI 01` (4 à 6 chiffres, `WW`, 2 lettres, 2 chiffres) ;
- ancien : `1234 AB 01` (4 chiffres, 2 lettres, 2 chiffres), encore en circulation et présent dans le parc Yango.

Une plaque hors format est refusée (`422 PLAQUE_INVALIDE`) avant tout appel à Yango.

## Conséquences
- Les noms composés de chiffres ou de symboles ne sont plus acceptés ; une exception se traite au back-office.
- La plateforme d'un appareil push est désormais acceptée sans tenir compte de la casse (`ANDROID`, envoyé par
  `tmk_push`, était refusé).
- Retirer l'ancien format de plaque, le jour où il ne circule plus, se fait dans `Immatriculations` et
  `Saisies.validerPlaque` (mobile).
