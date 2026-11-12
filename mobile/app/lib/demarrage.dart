import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'app.dart';
import 'core/config/app_config.dart';
import 'core/error/failure.dart';
import 'core/providers/core_providers.dart';
import 'features/auth/data/repositories_impl/auth_repository_impl.dart';

Future<void> demarrer(Config config, {required bool backoffice}) async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('fr');
  final auth = AuthRepositoryImpl(config);
  try {
    await auth.initialiser();
  } on Failure catch (e) {
    // Keycloak injoignable : l'écran de connexion s'affiche et la connexion réessaiera.
    debugPrint(e.message);
  }
  runApp(ProviderScope(
    overrides: [configProvider.overrideWithValue(config), authRepositoryProvider.overrideWithValue(auth)],
    child: ApplicationPartenaire(backoffice: backoffice),
  ));
}
