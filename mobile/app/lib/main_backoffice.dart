import 'src/config.dart';
import 'src/demarrage.dart';

/// Back-office Flutter Web : `flutter run -d chrome -t lib/main_backoffice.dart`.
Future<void> main() => demarrer(Config.backoffice(Uri.base), backoffice: true);
