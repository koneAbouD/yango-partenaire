# ADR 0035 — Publication de l'application mobile sur Google Play

- Statut : accepté — 2 décembre 2026.

## Contexte
L'application mobile (chauffeurs, prospecteurs, gestionnaires) se construisait en release avec la clé debug,
en version `0.1.0+1`, sans réduction du code. Google Play refuse un bundle signé avec la clé debug et exige un
`versionCode` croissant.

## Décisions
- **Play App Signing** : Google garde la clé de signature de l'application ; l'équipe ne détient qu'une **clé
  d'upload** (`upload`, RSA 2048), hors dépôt, sauvegardée avec ses mots de passe dans le coffre de l'équipe.
  Une clé d'upload perdue se réinitialise par le support Google, sans changer l'application.
- `android/key.properties` (ignoré, modèle `key.properties.example`) porte le chemin du keystore et les mots de
  passe. Absent, le build release reste signé avec la clé debug pour `flutter run --release` ; `construire_aab.sh`
  refuse alors de construire, ainsi que sans `API_URL` en https.
- Release : R8 (`isMinifyEnabled`, `isShrinkResources`) et Dart obfusqué (`--obfuscate`) ; les symboles sont gardés
  par version dans `build/symboles/<version>` pour lire les plantages.
- Version `1.0.0+1` pour le premier envoi ; le `+N` (versionCode) augmente à chaque envoi. L'identifiant
  `ci.tmk.partenaire` est définitif.
- Diffusion : test interne, puis test fermé avec des chauffeurs et prospecteurs, puis production en déploiement
  progressif. Compte Play Console de type Organisation (D-U-N-S), qui dispense du test fermé obligatoire de 14 jours.
- Construction manuelle depuis le Mac pour l'instant ; l'automatisation (GitHub Actions, compte de service Play
  Console, piste interne) viendra si les envois deviennent fréquents, la promotion en production restant manuelle.

## Conséquences
- La fiche Play Console exige une politique de confidentialité publique, un lien de suppression de compte, un compte
  de démonstration en production, la déclaration de sécurité des données (téléphone, position précise, photos,
  informations financières, identifiant d'appareil) et la déclaration des fonctionnalités financières : les avances
  aux chauffeurs peuvent relever de la politique « Prêts personnels » de Google et doivent être décrites exactement.
- iOS (App Store) n'est pas couvert par cette décision.
