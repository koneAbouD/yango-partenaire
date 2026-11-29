import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('le gestionnaire valide une avance de la file', (tester) async {
    tester.view.physicalSize = const Size(1400, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, [avance('a1', 'DEMANDEE', montant: 8000)])
      ..reponses['POST /avances/a1/validation'] = (200, avance('a1', 'RECHARGE_EN_COURS', montant: 8000));

    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('tache-avances')), findsOneWidget, reason: "l'accueil signale la file");
    await tester.tap(find.byKey(const Key('nav-credit')));
    await tester.pumpAndSettle();

    expect(find.text('8 000 FCFA'), findsNWidgets(2), reason: 'la ligne et le panneau de détail');
    expect(find.text('Tableau de bord'), findsNothing, reason: "réservé à l'administrateur");
    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();

    final validation = serveur.requetes.firstWhere((r) => r.method == 'POST');
    expect(validation.path, '/avances/a1/validation');
    expect(validation.data, {'decision': 'VALIDER'});
    expect(find.text('Avance validée'), findsOneWidget);
  });
}
