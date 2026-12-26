import 'cibles/cible_complete.dart';
import 'core/config/app_config.dart';
import 'demarrage.dart';

/// Application complète (chauffeur, prospecteur, gestion) : iOS et développement. Sur Android, les applications publiées
/// sont `main_chauffeur.dart` et `main_prospecteur.dart` (ADR 0039).
Future<void> main() => demarrer(Config.mobile(), cibleComplete);
