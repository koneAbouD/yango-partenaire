import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/providers/core_providers.dart';

import '../../../helpers/support.dart';

void main() {
  testWidgets('Keycloak injoignable : l\'écran de connexion s\'affiche avec la cause', (tester) async {
    await tester.pumpWidget(ProviderScope(
      overrides: [
        configProvider.overrideWithValue(Config.mobile()),
        authRepositoryProvider.overrideWithValue(
            FausseAuthentification(null, 'Service de connexion injoignable (http://localhost:8180/realms/partenaire).')),
        dioProvider.overrideWithValue(dioSimule(FauxServeur())),
      ],
      child: const ApplicationPartenaire(backoffice: true),
    ));
    await tester.pumpAndSettle();

    expect(find.text('Back-office Partenaire'), findsOneWidget);
    expect(find.byKey(const Key('erreur-connexion')), findsOneWidget);
    expect(find.textContaining('localhost:8180'), findsOneWidget);
    expect(tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Se connecter')).onPressed, isNotNull);
  });
}
