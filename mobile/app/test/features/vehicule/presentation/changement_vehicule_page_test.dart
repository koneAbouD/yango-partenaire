import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));
  const actuel = {'immatriculation': '1000AB01', 'marque': 'Kia', 'modele': 'Rio'};
  const nouveau = {'immatriculation': '2001CI01', 'marque': 'Toyota', 'modele': 'Yaris'};

  Future<void> ouvrirChangement(WidgetTester tester, FauxServeur serveur) async {
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    expect(find.text('Kia Rio'), findsOneWidget);
    // La tuile véhicule est dans la grille de raccourcis, en bas de l'accueil.
    await tester.scrollUntilVisible(find.byKey(const Key('bouton-ouvrir-changement-vehicule')), 200,
        scrollable: find.byType(Scrollable).first);
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-ouvrir-changement-vehicule')));
    await tester.pumpAndSettle();
    expect(find.textContaining('1000AB01'), findsOneWidget);
  }

  testWidgets('changement confirmé : plaque envoyée, nouveau véhicule sur l\'accueil', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/vehicule'] = (200, actuel)
      ..reponses['PUT /chauffeurs/moi/vehicule'] = (200, nouveau);

    await ouvrirChangement(tester, serveur);
    await tester.enterText(find.byKey(const Key('champ-plaque')), '2001 ci 01');
    await tester.tap(find.byKey(const Key('bouton-changer-vehicule')));
    await tester.pumpAndSettle();
    expect(find.textContaining('Votre véhicule actuel (1000AB01) sera retiré'), findsOneWidget);

    serveur.reponses['GET /chauffeurs/moi/vehicule'] = (200, nouveau);
    await tester.tap(find.byKey(const Key('bouton-confirmer-vehicule')));
    await tester.pumpAndSettle();

    expect(serveur.requetes.firstWhere((r) => r.method == 'PUT').data, {'immatriculation': '2001CI01'});
    expect(find.text('Véhicule changé : Toyota Yaris — 2001CI01'), findsOneWidget);
    expect(find.text('Toyota Yaris'), findsOneWidget);
    expect(find.text('2001CI01'), findsOneWidget);
  });

  testWidgets('refus du backend affiché sous le champ, rien n\'est changé', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/vehicule'] = (200, actuel)
      ..reponses['PUT /chauffeurs/moi/vehicule'] = (422, {
        'code': 'VEHICULE_DEJA_PRIS',
        'detail': 'Ce véhicule est déjà conduit par un autre chauffeur.',
      });

    await ouvrirChangement(tester, serveur);
    await tester.enterText(find.byKey(const Key('champ-plaque')), '2002CI01');
    await tester.tap(find.byKey(const Key('bouton-changer-vehicule')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-confirmer-vehicule')));
    await tester.pumpAndSettle();

    expect(find.text('Ce véhicule est déjà conduit par un autre chauffeur.'), findsOneWidget);
    expect(find.byKey(const Key('champ-plaque')), findsOneWidget);
  });

  testWidgets('plaque fantaisiste : format rappelé, aucun appel', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/vehicule'] = (200, actuel);

    await ouvrirChangement(tester, serveur);
    await tester.enterText(find.byKey(const Key('champ-plaque')), 'abc<>!!12');
    await tester.tap(find.byKey(const Key('bouton-changer-vehicule')));
    await tester.pumpAndSettle();

    expect(find.textContaining('Formats : AB-123-AB-01'), findsOneWidget);
    expect(find.byKey(const Key('bouton-confirmer-vehicule')), findsNothing);
    expect(serveur.requetes.where((r) => r.method == 'PUT'), isEmpty);
  });

  testWidgets('plaque vide : aucun appel', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/vehicule'] = (200, actuel);

    await ouvrirChangement(tester, serveur);
    await tester.tap(find.byKey(const Key('bouton-changer-vehicule')));
    await tester.pumpAndSettle();

    expect(find.text('Saisissez la plaque du véhicule.'), findsOneWidget);
    expect(serveur.requetes.where((r) => r.method == 'PUT'), isEmpty);
  });
}
