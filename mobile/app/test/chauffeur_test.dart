import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/src/auth/session.dart';

import 'support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  testWidgets('accueil : crédit disponible, dette et retenue automatique', (tester) async {
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Bonjour Awa Koné'), findsOneWidget);
    expect(find.byKey(const Key('credit-disponible')), findsOneWidget);
    expect(find.text('6 000 FCFA'), findsOneWidget);
    expect(find.textContaining('Retenue automatique active'), findsOneWidget);
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-recharge'))).onPressed, isNotNull);
  });

  testWidgets('accueil : recharge impossible quand le chauffeur est bloqué', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] =
          (200, situation(blocages: ['échéance en retard de plus de 3 jours']));

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Nouvelles recharges bloquées'), findsOneWidget);
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-recharge'))).onPressed, isNull);
  });

  testWidgets('demande de recharge bornée puis suivi', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['POST /avances'] = (201, avance('a1', 'DEMANDEE'))
      ..reponses['GET /avances/a1'] = (200, avance('a1', 'DEMANDEE'));

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-recharge')));
    await tester.pumpAndSettle();

    await tester.enterText(find.byKey(const Key('champ-montant')), '12000');
    await tester.pump();
    expect(find.text('Maximum 6 000 FCFA'), findsOneWidget);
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
