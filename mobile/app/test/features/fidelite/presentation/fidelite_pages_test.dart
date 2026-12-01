import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

Map<String, Object?> _fidelite({int points = 650}) => {
      'niveau': 'ARGENT', 'niveauSuivant': 'OR', 'seuilNiveauSuivant': 150, 'coursesDuMois': 90, 'points': points,
      'pointsParEchange': 500, 'valeurEchange': 2500,
      'promotions': [
        {'code': 'SEMAINE', 'libelle': 'Objectif semaine', 'recurrence': 'HEBDOMADAIRE',
         'metrique': 'COURSES_TERMINEES', 'progression': 42, 'objectif': 60, 'recompense': 3000, 'typeGain': 'MONTANT'},
      ],
      'recompenses': [_recompense('r1', 'VERSEE', 1000)],
      'codeParrainage': 'AB12CD34', 'filleuls': 2,
    };

Map<String, Object?> _recompense(String id, String statut, int montant) => {
      'id': id, 'chauffeurId': 'c1', 'type': 'PROMOTION', 'periode': '2026-W45', 'montant': montant, 'points': 0,
      'statut': statut, 'libelle': 'Objectif semaine', 'creeLe': '2026-11-09T05:00:00Z',
    };

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  testWidgets('espace fidélité : niveau, défis, parrainage et échange de points', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/fidelite'] = (200, _fidelite())
      ..reponses['POST /chauffeurs/moi/points/echange'] = (200, _recompense('r2', 'VERSEMENT_EN_COURS', 2500));

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(find.byKey(const Key('bouton-fidelite')), 200,
        scrollable: find.byType(Scrollable).first);
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-fidelite')));
    await tester.pumpAndSettle();

    expect(find.text('Niveau Argent'), findsOneWidget);
    expect(find.textContaining('90 / 150 courses'), findsOneWidget);
    expect(find.text('650 points'), findsOneWidget);
    expect(find.text('Objectif semaine'), findsWidgets);
    expect(find.textContaining('42 / 60'), findsOneWidget);
    // Le parrainage est plus bas sur la page : on y fait défiler la liste.
    await tester.scrollUntilVisible(find.byKey(const Key('code-parrainage')), 200,
        scrollable: find.byType(Scrollable).last);
    expect(find.textContaining('AB12CD34'), findsOneWidget);
    await tester.scrollUntilVisible(find.byKey(const Key('bouton-echanger')), -200,
        scrollable: find.byType(Scrollable).last);

    await tester.tap(find.byKey(const Key('bouton-echanger')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Échanger').last);
    await tester.pumpAndSettle();

    final echange = serveur.requetes.firstWhere((r) => r.path == '/chauffeurs/moi/points/echange');
    expect(echange.data, {'lots': 1});
    expect(find.textContaining('Échange enregistré'), findsOneWidget);
  });

  testWidgets('échange impossible sous le seuil de points', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/fidelite'] = (200, _fidelite(points: 120));

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(find.byKey(const Key('bouton-fidelite')), 200,
        scrollable: find.byType(Scrollable).first);
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-fidelite')));
    await tester.pumpAndSettle();

    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-echanger'))).onPressed, isNull);
  });

  testWidgets('back-office : validation d\'une prime en attente', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, <Object>[])
      ..reponses['GET /recompenses'] = (200, [_recompense('r9', 'EN_ATTENTE', 8000)])
      ..reponses['POST /recompenses/r9/validation'] = (200, _recompense('r9', 'VERSEMENT_EN_COURS', 8000));

    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('nav-fidelite')));
    await tester.pumpAndSettle();

    expect(find.text('8 000 FCFA'), findsOneWidget);
    expect(find.text('Niveaux'), findsNothing);
    await tester.tap(find.byKey(const Key('valider-r9')));
    await tester.pumpAndSettle();

    final post = serveur.requetes.firstWhere((r) => r.path == '/recompenses/r9/validation');
    expect(jsonDecode(jsonEncode(post.data)), {'accepter': true});
    expect(serveur.requetes.where((r) => r.method == 'GET' && r.path == '/recompenses').first.queryParameters,
        {'statut': 'EN_ATTENTE'});
  });

  testWidgets('back-office : l\'administrateur crée une promotion', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, <Object>[])
      ..reponses['GET /promotions'] = (200, <Object>[])
      ..reponses['POST /promotions'] = (201, {
        'id': 'p1', 'code': 'WEEKEND', 'libelle': 'Week-end', 'actif': true, 'budgetMax': null, 'budgetConsomme': 0,
        'definition': <String, Object>{},
      });

    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'ADMIN'})), backoffice: true));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('nav-fidelite')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('onglet-/gestion/promotions')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouvelle-promotion')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-code')), 'weekend');
    await tester.enterText(find.byKey(const Key('champ-libelle')), 'Week-end');
    await tester.enterText(find.byKey(const Key('champ-seuil')), '40');
    await tester.enterText(find.byKey(const Key('champ-valeur')), '2000');
    await tester.pump();
    expect(find.textContaining('au moins 40 courses, gain : 2000 FCFA'), findsOneWidget);
    await tester.ensureVisible(find.byKey(const Key('bouton-creer-promotion')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-creer-promotion')));
    await tester.pumpAndSettle();

    final post = serveur.requetes.firstWhere((r) => r.method == 'POST' && r.path == '/promotions');
    final corps = jsonDecode(jsonEncode(post.data)) as Map<String, dynamic>;
    expect(corps['code'], 'WEEKEND');
    expect(corps['definition']['conditions'][0], {'metrique': 'COURSES_TERMINEES', 'operateur': '>=', 'valeur': 40});
    expect(corps['definition']['recompense'], {'type': 'MONTANT', 'valeur': 2000});
    expect(find.text('Promotion créée'), findsOneWidget);
  });

  testWidgets('niveaux : modification en pleine page, envoyée puis liste relue', (tester) async {
    tester.view.physicalSize = const Size(1400, 1100);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    Map<String, Object?> or({int seuil = 120}) => {
          'code': 'OR', 'ordre': 3, 'libelle': 'Or', 'seuilCourses': seuil, 'plafondCredit': 30000,
          'delaiHeures': 72, 'nombreVersements': 1, 'validationAuto': true, 'multiplicateurPoints': 1.5,
          'workRuleId': 'wr-or',
        };
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, <Object>[])
      ..reponses['GET /niveaux'] = (200, [or()])
      ..reponses['PUT /niveaux/OR'] = (200, or(seuil: 150));
    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'ADMIN'})), backoffice: true));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('nav-fidelite')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('onglet-/gestion/niveaux')));
    await tester.pumpAndSettle();

    await tester.tap(find.byTooltip('Modifier'));
    await tester.pumpAndSettle();
    // Une page (retour, barre d'actions), pas une fenêtre.
    expect(find.byType(Dialog), findsNothing);
    expect(find.byKey(const Key('retour-formulaire')), findsOneWidget);
    expect(find.text('Niveau Or'), findsOneWidget);

    await tester.enterText(find.byKey(const Key('champ-seuil-niveau')), '150');
    await tester.pump();
    serveur.reponses['GET /niveaux'] = (200, [or(seuil: 150)]);
    await tester.tap(find.byKey(const Key('bouton-enregistrer-niveau')));
    await tester.pumpAndSettle();

    final envoi = serveur.requetes.lastWhere((r) => r.method == 'PUT');
    expect((envoi.data as Map)['seuilCourses'], 150);
    expect(find.byKey(const Key('retour-formulaire')), findsNothing);
    expect(find.text('Dès 150 courses/mois'), findsOneWidget);
  });
}
