import 'cibles/cible_backoffice.dart';
import 'core/config/app_config.dart';
import 'demarrage.dart';

/// Back-office Flutter Web : `flutter run -d chrome -t lib/main_backoffice.dart`.
Future<void> main() => demarrer(Config.backoffice(Uri.base), cibleBackoffice);
