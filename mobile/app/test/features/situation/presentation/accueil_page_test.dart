import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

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

  testWidgets('une erreur serveur est affichée avec « Réessayer »', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] =
          (422, {'code': 'PROFIL_CHAUFFEUR_INTROUVABLE', 'detail': 'Aucun chauffeur du parc ne correspond à ce compte'});

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Aucun chauffeur du parc ne correspond à ce compte'), findsOneWidget);
    expect(find.text('Réessayer'), findsOneWidget);
  });
}
