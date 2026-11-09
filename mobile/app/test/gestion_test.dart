import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/src/auth/session.dart';

import 'support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('sans session, la page de connexion est affichée', (tester) async {
    await tester.pumpWidget(application(FauxServeur(), null));
    await tester.pumpAndSettle();

    expect(find.text('Se connecter'), findsOneWidget);
    expect(find.textContaining('code par SMS'), findsOneWidget);
  });

  testWidgets("un chauffeur n'a pas accès au back-office web", (tester) async {
    await tester.pumpWidget(application(FauxServeur(), Session.depuisJeton(jeton({'CHAUFFEUR'})), backoffice: true));
    await tester.pumpAndSettle();

    expect(find.text("Ce compte n'a pas accès à cet espace."), findsOneWidget);
  });

  testWidgets('le gestionnaire valide une avance de la file', (tester) async {
    tester.view.physicalSize = const Size(1400, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, [avance('a1', 'DEMANDEE', montant: 8000)])
      ..reponses['POST /avances/a1/validation'] = (200, avance('a1', 'RECHARGE_EN_COURS', montant: 8000));

    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
    await tester.pumpAndSettle();

    expect(find.text('8 000 FCFA'), findsOneWidget);
    expect(find.text('Tableau de bord'), findsNothing, reason: "réservé à l'administrateur");
    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();

    final validation = serveur.requetes.firstWhere((r) => r.method == 'POST');
    expect(validation.path, '/avances/a1/validation');
    expect(validation.data, {'decision': 'VALIDER'});
    expect(find.text('Avance validée'), findsOneWidget);
  });
}
