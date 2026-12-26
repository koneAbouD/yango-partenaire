import 'cibles/cible_chauffeur.dart';
import 'core/config/app_config.dart';
import 'demarrage.dart';

/// Application Android des chauffeurs : `flutter run --flavor chauffeur -t lib/main_chauffeur.dart`.
Future<void> main() => demarrer(Config.mobile(), cibleChauffeur);
