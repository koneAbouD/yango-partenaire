import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../helpers/support.dart';

Map<String, Object?> _vehicule(String id, String plaque, String marque, String modele,
        {int annee = 2020, String couleur = 'Белый', String statut = 'working', List<String> conducteurs = const []}) =>
    {
      'yangoCarId': id, 'immatriculation': plaque, 'marque': marque, 'modele': modele, 'annee': annee,
      'couleur': couleur, 'statut': statut, 'conducteurs': conducteurs,
    };

Future<FauxServeur> _ouvrirListe(WidgetTester tester) async {
  tester.view.physicalSize = const Size(1400, 1100);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
  final serveur = FauxServeur()
    ..reponses['GET /avances'] = (200, <Object>[])
    ..reponses['GET /chauffeurs'] = (200, <Object>[])
    ..reponses['GET /vehicules/demandes'] = (200, <Object>[])
    ..reponses['GET /vehicules'] = (200, [
      _vehicule('car-1', '1000AB01', 'Kia', 'Rio', annee: 2019, conducteurs: ['Awa Koné']),
      _vehicule('car-2', 'AB123CD01', 'Toyota', 'Corolla', annee: 2022, couleur: 'GRIS', conducteurs: ['Éric Zadi']),
      _vehicule('car-3', 'EF456GH01', 'Suzuki', 'Dzire', annee: 2021, statut: 'repairing'),
    ]);
  await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('nav-parc')));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('onglet-/gestion/vehicules')));
  await tester.pumpAndSettle();
  return serveur;
}

List<String> _ordre(WidgetTester tester) => tester
    .widgetList<InkWell>(find.byWidgetPredicate((w) => w is InkWell && '${w.key}'.contains('ligne-vehicule-')))
    .map((w) => RegExp(r'car-\d+').firstMatch('${w.key}')!.group(0)!)
    .toList();

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('véhicules en tableau : tout le parc chargé, statut, couleur, chauffeur, onglets à compteurs',
      (tester) async {
    final serveur = await _ouvrirListe(tester);

    expect(serveur.requetes.lastWhere((r) => r.path == '/vehicules').queryParameters['limite'], 500);
    for (final entete in ['Plaque', 'Véhicule', 'Année', 'Couleur', 'Chauffeur']) {
      expect(find.text(entete), findsOneWidget);
    }
    expect(_ordre(tester), ['car-1', 'car-2', 'car-3']);
    expect(find.text('Kia Rio'), findsOneWidget);
    expect(find.text('Blanc'), findsWidgets);
    expect(find.text('Gris'), findsOneWidget);
    expect(find.text('Aucun chauffeur lié'), findsOneWidget);
    expect(find.text('En réparation'), findsOneWidget);
    expect(find.text('Tous  3'), findsOneWidget);
    expect(find.text('À l\'arrêt  0'), findsNothing);

    await tester.tap(find.text('Sans chauffeur  1'));
    await tester.pumpAndSettle();
    expect(_ordre(tester), ['car-3']);
  });

  testWidgets('recherche pendant la frappe (plaque avec tirets, chauffeur sans accents), tri par année',
      (tester) async {
    await _ouvrirListe(tester);

    await tester.enterText(find.byKey(const Key('recherche-vehicules')), 'ab-123');
    await tester.pump();
    expect(_ordre(tester), ['car-2']);
    await tester.enterText(find.byKey(const Key('recherche-vehicules')), 'eric');
    await tester.pump();
    expect(_ordre(tester), ['car-2']);
    await tester.enterText(find.byKey(const Key('recherche-vehicules')), 'dzire');
    await tester.pump();
    expect(_ordre(tester), ['car-3']);
    await tester.enterText(find.byKey(const Key('recherche-vehicules')), '');
    await tester.pump();

    // Premier clic : les plus récents d'abord.
    await tester.tap(find.byKey(const Key('tri-annee')));
    await tester.pump();
    expect(_ordre(tester), ['car-2', 'car-3', 'car-1']);

    await tester.tap(find.byKey(const Key('ligne-vehicule-car-3')));
    await tester.pumpAndSettle();
    expect(find.text('Plaque'), findsNothing);
  });

  testWidgets('petit écran : lignes compactes sans en-têtes', (tester) async {
    await _ouvrirListe(tester);
    tester.view.physicalSize = const Size(800, 1100);
    await tester.pumpAndSettle();

    expect(find.text('Année'), findsNothing);
    expect(_ordre(tester), ['car-1', 'car-2', 'car-3']);
    expect(tester.takeException(), isNull);
  });
}
