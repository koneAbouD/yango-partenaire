import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/chauffeur/presentation/pages/chauffeurs_page.dart';

import '../../helpers/support.dart';

Map<String, Object?> _chauffeur(String id, String prenom, String nom,
        {String telephone = '2250507503093',
        String work = 'working',
        String? presence = 'offline',
        int? solde = 0,
        String niveau = 'BRONZE'}) =>
    {
      'id': id, 'prenom': prenom, 'nom': nom, 'telephone': telephone, 'statut': 'ACTIF', 'niveau': niveau,
      'retenueAutorisee': false, 'workStatusYango': work, 'currentStatusYango': presence, 'soldeYango': solde,
      'limiteSoldeYango': -5,
    };

Future<FauxServeur> _ouvrirListe(WidgetTester tester) async {
  tester.view.physicalSize = const Size(1400, 1100);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
  final serveur = FauxServeur()
    ..reponses['GET /avances'] = (200, <Object>[])
    ..reponses['GET /chauffeurs'] = (200, [
      _chauffeur('c1', 'Augustin', 'Atchrala', solde: 14627, presence: 'free', niveau: 'OR'),
      _chauffeur('c2', 'Hamed', 'Bamba', telephone: '2250556640644', solde: 11511, presence: 'in_order_busy'),
      _chauffeur('c3', 'Claver', 'Bi', solde: -580),
      _chauffeur('c4', 'Éric', 'Zadi', work: 'fired', solde: -1222),
    ]);
  await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('nav-parc')));
  await tester.pumpAndSettle();
  return serveur;
}

List<String> _ordre(WidgetTester tester) => tester
    .widgetList<InkWell>(find.byWidgetPredicate((w) => w is InkWell && '${w.key}'.contains('ligne-chauffeur-')))
    .map((w) => '${w.key}'.replaceAll(RegExp(r"[^a-z0-9-]"), '').replaceFirst('ligne-chauffeur-', ''))
    .toList();

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  test('téléphone lisible et présence Yango', () {
    expect(telephoneLisible('2250507503093'), '+225 05 07 50 30 93');
    expect(telephoneLisible('••••••••0304'), '••••••••0304');
    expect(presenceYango('free').$1, 'En ligne');
    expect(presenceYango('in_order_free').$1, 'Commande en cours');
    expect(presenceYango('offline').$1, 'Hors ligne');
  });

  testWidgets('liste en tableau : tout le parc chargé, licenciés à part, présence, solde et limite', (tester) async {
    final serveur = await _ouvrirListe(tester);

    final requete = serveur.requetes.lastWhere((r) => r.path == '/chauffeurs');
    expect(requete.queryParameters['limite'], 500);
    expect(find.text('Nom complet'), findsOneWidget);
    expect(find.text('Solde et limite'), findsOneWidget);
    expect(_ordre(tester), ['c1', 'c2', 'c3']);
    expect(find.text('+225 05 56 64 06 44'), findsOneWidget);
    expect(find.text('En ligne'), findsWidgets);
    expect(find.text('Commande en cours'), findsWidgets);
    expect(find.text('-580 FCFA'), findsOneWidget);
    expect(find.text('Tous  3'), findsOneWidget);
    expect(find.text('Solde négatif  1'), findsOneWidget);

    await tester.tap(find.text('Licenciés  1'));
    await tester.pumpAndSettle();
    expect(_ordre(tester), ['c4']);
  });

  testWidgets('recherche pendant la frappe (sans accents, par téléphone) et tri par solde', (tester) async {
    await _ouvrirListe(tester);

    await tester.enterText(find.byKey(const Key('recherche-chauffeurs')), 'bamba');
    await tester.pump();
    expect(_ordre(tester), ['c2']);
    await tester.enterText(find.byKey(const Key('recherche-chauffeurs')), '0556');
    await tester.pump();
    expect(_ordre(tester), ['c2']);
    await tester.enterText(find.byKey(const Key('recherche-chauffeurs')), '');
    await tester.pump();

    // Premier clic : soldes décroissants ; second : croissants.
    await tester.tap(find.byKey(const Key('tri-solde')));
    await tester.pump();
    expect(_ordre(tester), ['c1', 'c2', 'c3']);
    await tester.tap(find.byKey(const Key('tri-solde')));
    await tester.pump();
    expect(_ordre(tester), ['c3', 'c2', 'c1']);

    await tester.tap(find.byKey(const Key('ligne-chauffeur-c3')));
    await tester.pumpAndSettle();
    expect(find.byType(ChauffeursPage), findsNothing);
  });

  testWidgets('petit écran : lignes compactes sans en-têtes', (tester) async {
    await _ouvrirListe(tester);
    tester.view.physicalSize = const Size(800, 1100);
    await tester.pumpAndSettle();

    expect(find.text('Nom complet'), findsNothing);
    expect(_ordre(tester), ['c1', 'c2', 'c3']);
    expect(tester.takeException(), isNull);
  });
}
