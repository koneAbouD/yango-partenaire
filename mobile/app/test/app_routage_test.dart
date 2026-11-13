import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import 'helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('sans session, la page de connexion est affichée', (tester) async {
    await tester.pumpWidget(application(FauxServeur(), null));
    await tester.pumpAndSettle();

    expect(find.text('Recevoir le code par WhatsApp'), findsOneWidget);
    expect(find.text('Se connecter avec un mot de passe'), findsOneWidget);
  });

  testWidgets("un chauffeur n'a pas accès au back-office web", (tester) async {
    await tester.pumpWidget(application(FauxServeur(), Session.depuisJeton(jeton({'CHAUFFEUR'})), backoffice: true));
    await tester.pumpAndSettle();

    expect(find.text("Ce compte n'a pas accès à cet espace."), findsOneWidget);
  });
}
