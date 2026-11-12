import 'core/config/app_config.dart';
import 'demarrage.dart';

/// Application mobile : espace chauffeur (connexion par téléphone + SMS) et espace gestionnaire.
Future<void> main() => demarrer(Config.mobile(), backoffice: false);
