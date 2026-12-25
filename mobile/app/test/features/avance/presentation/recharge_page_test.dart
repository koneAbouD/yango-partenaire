import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('demande de recharge bornée puis suivi', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['POST /avances'] = (201, avance('a1', 'DEMANDEE'))
      ..reponses['GET /avances/a1'] = (200, avance('a1', 'DEMANDEE'));

    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'CHAUFFEUR'}))));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-recharge')));
    await tester.pumpAndSettle();

    await tester.enterText(find.byKey(const Key('champ-montant')), '12000');
    await tester.pump();
    expect(find.text('Maximum 6 000 FCFA'), findsOneWidget);
    // Montants proposés : seulement ceux que le crédit permet.
    expect(tester.widgetList<ChoiceChip>(find.byType(ChoiceChip)).map((c) => (c.label as Text).data),
        ['2 000 FCFA', '5 000 FCFA']);
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-envoyer'))).onPressed, isNull);

    await tester.enterText(find.byKey(const Key('champ-montant')), '5000');
    await tester.pump();
    await tester.tap(find.byKey(const Key('bouton-envoyer')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Confirmer'));
    await tester.pumpAndSettle();

    final post = serveur.requetes.firstWhere((r) => r.method == 'POST');
    expect(post.data, {'montant': 5000});
    expect(post.headers['Idempotency-Key'], isNotEmpty);
    expect(find.text('Demande envoyée'), findsOneWidget);
  });
}
