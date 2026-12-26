# ADR 0039 — Applications Android séparées, chauffeur et prospecteur

- Statut : accepté — 25 décembre 2026.

## Contexte
L'APK unique pesait 55 Mo, trop pour des téléphones et des forfaits modestes. Il portait trois fois l'application (une
par type de processeur, dont x86_64 réservé aux émulateurs), sans compression, avec le code des trois espaces
(chauffeur, prospecteur, gestion) quel que soit l'utilisateur.

## Décisions
- **Une base de code, deux applications Android** : variantes Gradle `chauffeur` (`ci.tmk.partenaire`, « Partenaire TMK »,
  dans la continuité de l'application existante) et `prospecteur` (`ci.tmk.partenaire.prospecteur`, « TMK Prospecteur »).
  Elles s'installent côte à côte.
- Chaque application a son point d'entrée et n'importe que son `Espace` (`lib/cibles/`) : Dart retire le reste du code.
  `test/cibles_test.dart` échoue si un import ramène les pages d'un autre public.
- **L'espace gestion quitte les applications Android** : il reste sur le back-office web, et dans l'application complète
  (`lib/main.dart`), gardée pour iOS et le développement. Un compte sans espace dans l'application est orienté vers la bonne.
- Notifications push : application chauffeur seulement, comme avant. L'application prospecteur n'est pas déclarée dans
  Firebase.
- APK distribués directement (`construire_apk.sh`) : un fichier par processeur (arm64, arm32), bibliothèques natives
  compressées, français seul. Contrepartie de la compression : Android garde l'APK et les bibliothèques décompressées, la
  place occupée une fois installée est un peu plus grande. L'AAB n'est pas concerné, Google Play compresse lui-même.

## Conséquences
- Le découpage par processeur et la compression font l'essentiel du gain ; la séparation des publics retire environ 1 Mo
  de code par processeur avant compression. Le moteur Flutter (5,3 Mo compressés) fixe le plancher.
- Toute commande Flutter Android exige `--flavor` et le point d'entrée correspondant.
- Prospecteurs déjà équipés : **envoyer les dossiers hors ligne avant de changer d'application**, ils sont dans le
  stockage privé de l'ancienne. La nouvelle application compte comme un nouveau téléphone : connexion à valider (ADR 0017).
- Google Play : deux fiches, deux versions à envoyer.
