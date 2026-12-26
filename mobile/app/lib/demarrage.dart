import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'app.dart';
import 'cibles/cible.dart';
import 'core/config/app_config.dart';
import 'core/providers/core_providers.dart';
import 'core/widgets/zone_barre_systeme.dart';

/// L'application s'affiche aussitôt ; l'état d'authentification (session à rouvrir, code d'accès) se résout
/// ensuite (voir `AuthController.demarrer`).
Future<void> demarrer(Config config, Cible cible) async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('fr');
  // Mobile bord à bord sur toutes les versions d'Android (imposé à partir d'Android 15) : chaque page réserve la
  // place de la barre de navigation du système (`ZoneBarreSysteme`).
  if (!cible.backoffice) {
    await SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
    SystemChrome.setSystemUIOverlayStyle(ZoneBarreSysteme.styleBarreNavigation(Brightness.light));
  }
  for (final espace in cible.espaces) {
    await espace.preparer?.call();
  }
  runApp(ProviderScope(
    overrides: [
      configProvider.overrideWithValue(config),
      cibleProvider.overrideWithValue(cible),
      for (final espace in cible.espaces) ...espace.surcharges,
    ],
    child: const ApplicationPartenaire(),
  ));
}
