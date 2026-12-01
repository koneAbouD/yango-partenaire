import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/notification/presentation/pages/notifications_page.dart';

import '../../helpers/support.dart';

Map<String, Object?> _notification(String id, String gabarit, String titre, String contenu, DateTime le,
        {String? reference}) =>
    {
      'id': id, 'canal': 'PUSH', 'gabarit': gabarit, 'titre': titre, 'contenu': contenu, 'statut': 'ENVOYEE',
      'creeLe': le.toUtc().toIso8601String(), 'reference': reference,
    };

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  Future<FauxServeur> ouvrir(WidgetTester tester, List<Object> notifications) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /notifications'] = (200, notifications)
      ..reponses['GET /avances/a1'] = (200, avance('a1', 'EN_COURS'));
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    GoRouter.of(tester.element(find.byKey(const Key('entete-menu')))).push('/chauffeur/notifications');
    await tester.pumpAndSettle();
    return serveur;
  }

  test('jours, montants et écrans liés', () {
    final maintenant = DateTime(2026, 12, 1, 15);
    expect(libelleJour(DateTime(2026, 12, 1, 8), maintenant), 'Aujourd\'hui');
    expect(libelleJour(DateTime(2026, 11, 30, 23), maintenant), 'Hier');
    expect(libelleJour(DateTime(2026, 11, 27), maintenant), 'vendredi 27 novembre');
    expect(libelleJour(DateTime(2025, 11, 27), maintenant), 'jeudi 27 novembre 2025');
    expect(montantDe('Votre solde a été rechargé de 12 500 FCFA. À rembourser'), '12 500 FCFA');
    expect(montantDe('Ce mois-ci vous êtes au niveau Or.'), isNull);
    expect(StyleNotification.de('VEHICULE_AFFECTE').theme, ThemeNotification.vehicule);
    expect(StyleNotification.de('RETENUE_EFFECTUEE').signe, '−');
  });

  testWidgets('regroupées par jour, montant mis en avant, filtre par thème, toucher ouvre l\'avance',
      (tester) async {
    final maintenant = DateTime.now();
    final serveur = await ouvrir(tester, [
      _notification('n1', 'RECHARGE_EFFECTUEE', 'Recharge effectuée',
          'Votre solde Yango a été rechargé de 5 000 FCFA. À rembourser avant le 05/12/2026.', maintenant,
          reference: 'a1'),
      _notification('n2', 'RECOMPENSE_VERSEE', 'Prime reçue',
          '1 500 FCFA ont été crédités sur votre solde Yango : défi du week-end.',
          maintenant.subtract(const Duration(days: 1))),
      _notification('n3', 'VEHICULE_AFFECTE', 'Véhicule affecté', 'Le véhicule 1000AB01 vous est affecté.',
          maintenant.subtract(const Duration(days: 1))),
    ]);

    expect(find.text('AUJOURD\'HUI'), findsOneWidget);
    expect(find.text('HIER'), findsOneWidget);
    expect(find.text('5 000 FCFA'), findsOneWidget);
    expect(find.text('+ 1 500 FCFA'), findsOneWidget);

    await tester.tap(find.byKey(const Key('filtre-vehicule')));
    await tester.pumpAndSettle();
    expect(find.text('Véhicule affecté'), findsOneWidget);
    expect(find.text('Prime reçue'), findsNothing);

    await tester.tap(find.byKey(const Key('filtre-toutes')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('notification-n1')));
    await tester.pumpAndSettle();
    expect(serveur.requetes.any((r) => r.path == '/avances/a1'), isTrue);
  });

  testWidgets('aucune notification : invitation, pas de filtres', (tester) async {
    await ouvrir(tester, []);
    expect(find.text('Aucune notification'), findsOneWidget);
    expect(find.byKey(const Key('filtre-toutes')), findsNothing);
  });
}
