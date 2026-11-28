import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  Future<void> ouvrirVehicules(WidgetTester tester, Map<String, Object?> historique) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/historique'] = (200, historique);
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    GoRouter.of(tester.element(find.byKey(const Key('entete-menu')))).push('/chauffeur/historique');
    await tester.pumpAndSettle();
    await tester.tap(find.text('Véhicules'));
    await tester.pumpAndSettle();
  }

  testWidgets('historique : changements de véhicule, par le chauffeur et par Yango', (tester) async {
    await ouvrirVehicules(tester, {
      'avances': <Object>[],
      'remboursements': <Object>[],
      'changementsVehicule': [
        {
          'date': '2026-11-27T10:00:00Z', 'origine': 'YANGO',
          'ancienneImmatriculation': '2001CI01', 'ancienLibelle': 'Toyota Yaris',
        },
        {
          'date': '2026-11-20T10:00:00Z', 'origine': 'APPLICATION',
          'ancienneImmatriculation': '1000AB01', 'ancienLibelle': 'Kia Rio',
          'nouvelleImmatriculation': '2001CI01', 'nouveauLibelle': 'Toyota Yaris',
        },
      ],
    });

    expect(find.text('Véhicule retiré : 2001CI01'), findsOneWidget);
    expect(find.text('Par Yango'), findsOneWidget);
    expect(find.text('1000AB01 → 2001CI01'), findsOneWidget);
    expect(find.textContaining('Kia Rio → Toyota Yaris'), findsOneWidget);
    expect(find.text('Par vous'), findsOneWidget);
  });

  testWidgets('historique : aucun changement de véhicule', (tester) async {
    await ouvrirVehicules(tester, {'avances': <Object>[], 'remboursements': <Object>[]});

    expect(find.text('Aucun changement de véhicule pour le moment'), findsOneWidget);
  });
}
