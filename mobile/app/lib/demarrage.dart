import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:tmk_push/tmk_push.dart';

import 'app.dart';
import 'core/config/app_config.dart';
import 'core/providers/core_providers.dart';

/// L'application s'affiche aussitôt ; l'état d'authentification (session à rouvrir, code d'accès) se résout
/// ensuite (voir `AuthController.demarrer`).
Future<void> demarrer(Config config, {required bool backoffice}) async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('fr');
  // Notifications push (mobile) : sans google-services.json, l'échec est absorbé et l'application démarre.
  if (!backoffice) await PushService.instance.initialiser();
  runApp(ProviderScope(
    overrides: [configProvider.overrideWithValue(config)],
    child: ApplicationPartenaire(backoffice: backoffice),
  ));
}
