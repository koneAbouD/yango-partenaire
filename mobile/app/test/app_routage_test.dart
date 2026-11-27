import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import 'helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('sans session, la page de connexion est affichée', (tester) async {
    await tester.pumpWidget(application(FauxServeur(), null));
    await tester.pumpAndSettle();

    expect(find.text('Continuer'), findsOneWidget);
    expect(find.text('Veuillez saisir votre numéro de téléphone afin de vous identifier.'), findsOneWidget);
    expect(find.text('Se connecter avec un mot de passe'), findsNothing);
    expect(find.byKey(const Key('logo-application')), findsOneWidget);
  });

  testWidgets("un chauffeur n'a pas accès au back-office web", (tester) async {
    await tester.pumpWidget(application(FauxServeur(), Session.depuisJeton(jeton({'CHAUFFEUR'})), backoffice: true));
    await tester.pumpAndSettle();

    expect(find.text("Ce compte n'a pas accès à cet espace."), findsOneWidget);
  });
}
