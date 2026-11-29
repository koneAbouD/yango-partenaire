import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../helpers/support.dart';

Map<String, Object?> _fiche({String plaque = '1000AB01', String statut = 'working', bool aJour = true}) => {
      'yangoCarId': 'car-1', 'immatriculation': plaque, 'marque': 'Kia', 'modele': 'Rio', 'annee': 2019,
      'couleur': 'BLANC', 'couleurYango': 'Белый', 'boite': 'MANUELLE', 'statut': statut, 'indicatif': 'car-1',
      'conducteurs': ['Awa Koné'],
      'chauffeurs': [
        {'id': 'c1', 'nom': 'Awa Koné', 'telephone': '••••••••0304', 'statut': 'ACTIF'}
      ],
      'historique': [
        {'date': '2026-11-28T10:00:00Z', 'chauffeurId': 'c1', 'chauffeur': 'Awa Koné', 'evenement': 'PRIS',
         'origine': 'GESTION'},
        {'date': '2026-11-20T10:00:00Z', 'chauffeurId': 'c2', 'chauffeur': 'Yao Kouassi', 'evenement': 'QUITTE',
         'origine': 'YANGO'},
      ],
      'aJour': aJour,
    };

FauxServeur _serveur(Map<String, Object?> fiche) => FauxServeur()
  ..reponses['GET /avances'] = (200, <Object>[])
  ..reponses['GET /vehicules/demandes'] = (200, <Object>[])
  ..reponses['GET /vehicules'] = (200, [
    {'yangoCarId': 'car-1', 'immatriculation': '1000AB01', 'marque': 'Kia', 'modele': 'Rio', 'statut': 'working',
     'conducteurs': ['Awa Koné']}
  ])
  ..reponses['GET /vehicules/car-1'] = (200, fiche);

Future<void> _ouvrirFiche(WidgetTester tester, FauxServeur serveur, Set<String> roles) async {
  tester.view.physicalSize = const Size(1400, 1100);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
  await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton(roles)), backoffice: true));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('nav-parc')));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('onglet-/gestion/vehicules')));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('ligne-vehicule-car-1')));
  await tester.pumpAndSettle();
}

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('fiche véhicule : identité, caractéristiques, chauffeurs liés et historique', (tester) async {
    final serveur = _serveur(_fiche());
    await _ouvrirFiche(tester, serveur, {'GESTIONNAIRE'});

    expect(find.byKey(const Key('plaque-fiche-vehicule')), findsOneWidget);
    expect(find.text('En service'), findsOneWidget);
    expect(find.text('Kia Rio · 2019 · Blanc'), findsOneWidget);
    expect(find.text('Manuelle'), findsOneWidget);
    expect(find.text('Chauffeurs liés'), findsWidgets);
    expect(find.text('Awa Koné a pris le véhicule'), findsOneWidget);
    expect(find.text('Yao Kouassi a quitté le véhicule'), findsOneWidget);
    expect(find.textContaining('par la gestion'), findsOneWidget);

    // Le chauffeur lié ouvre sa fiche.
    await tester.tap(find.byKey(const Key('chauffeur-lie-c1')));
    await tester.pumpAndSettle();
    expect(serveur.requetes.any((r) => r.path == '/chauffeurs/c1'), isTrue);
  });

  testWidgets('fiche véhicule : modification en action d\'en-tête, fiche relue ensuite', (tester) async {
    final serveur = _serveur(_fiche())
      ..reponses['PATCH /vehicules/car-1'] = (200, _fiche(plaque: 'AB777CD01', statut: 'repairing'));
    await _ouvrirFiche(tester, serveur, {'ADMIN'});

    await tester.tap(find.byKey(const Key('bouton-modifier-vehicule')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('vehicule-plaque')), 'ab-777-cd-01');
    await tester.tap(find.text('En réparation'));
    serveur.reponses['GET /vehicules/car-1'] = (200, _fiche(plaque: 'AB777CD01', statut: 'repairing'));
    await tester.tap(find.byKey(const Key('bouton-enregistrer-vehicule')));
    await tester.pumpAndSettle();

    final patch = serveur.requetes.singleWhere((r) => r.method == 'PATCH');
    expect(jsonDecode(jsonEncode(patch.data)), {
      'marque': 'Kia', 'modele': 'Rio', 'annee': 2019, 'couleur': 'BLANC', 'immatriculation': 'AB777CD01',
      'boite': 'MANUELLE', 'statut': 'repairing',
    });
    expect(find.text('AB777CD01'), findsWidgets);
    expect(find.text('En réparation'), findsOneWidget);
  });

  testWidgets('fiche véhicule : lecture seule pour le superviseur, modification bloquée hors ligne', (tester) async {
    await _ouvrirFiche(tester, _serveur(_fiche()), {'SUPERVISEUR'});
    expect(find.byKey(const Key('bouton-modifier-vehicule')), findsNothing);
  });

  testWidgets('fiche véhicule : copie locale si Yango ne répond pas', (tester) async {
    await _ouvrirFiche(tester, _serveur(_fiche(aJour: false)), {'GESTIONNAIRE'});
    expect(find.textContaining('copie locale'), findsOneWidget);
    final bouton = tester.widget<FilledButton>(find.byKey(const Key('bouton-modifier-vehicule')));
    expect(bouton.onPressed, isNull);
  });
}
