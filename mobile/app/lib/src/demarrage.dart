import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'app.dart';
import 'auth/authentification.dart';
import 'config.dart';
import 'providers.dart';

Future<void> demarrer(Config config, {required bool backoffice}) async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('fr');
  final auth = AuthentificationOidc(config);
  await auth.initialiser();
  runApp(ProviderScope(
    overrides: [configProvider.overrideWithValue(config), authProvider.overrideWithValue(auth)],
    child: ApplicationPartenaire(backoffice: backoffice),
  ));
}
