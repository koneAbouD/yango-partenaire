import 'cibles/cible_prospecteur.dart';
import 'core/config/app_config.dart';
import 'demarrage.dart';

/// Application Android des prospecteurs : `flutter run --flavor prospecteur -t lib/main_prospecteur.dart`.
Future<void> main() => demarrer(Config.mobile(), cibleProspecteur);
