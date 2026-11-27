import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/prospection/presentation/providers/prospection_providers.dart';

import '../../../helpers/faux_prospection.dart';
import '../../../helpers/support.dart';

Widget applicationProspection(FauxServeur serveur, Session session, BrouillonsEnMemoire local,
        {bool backoffice = false}) =>
    ProviderScope(
      overrides: [
        configProvider.overrideWithValue(Config.mobile()),
        authFixe(session),
        dioProvider.overrideWithValue(dioSimule(serveur)),
        brouillonRepositoryProvider.overrideWithValue(local),
        captureRepositoryProvider.overrideWithValue(FausseCapture()),
      ],
      child: ApplicationPartenaire(backoffice: backoffice),
    );

Map<String, Object?> gains({int estimation = 4000}) => {
      'inscrits': 3, 'enValidation': 1, 'crees': 2, 'actives': 1, 'retenus': 0, 'activationsDuMois': 1,
      'majorationPalier': 0, 'prochainPalierA': 11, 'estimationDuMois': estimation, 'releves': <Object>[],
      'pipeline': [
        {
          'inscription': inscriptionJson('i1', 'CREEE')..['chauffeurId'] = 'c1',
          'coursesFenetreActivation': 4, 'seuilActivation': 10, 'coursesFenetreRetention': 4, 'seuilRetention': 60,
          'active': false, 'retenu': false,
        },
      ],
    };

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final prospecteur = Session.depuisJeton(jeton({'PROSPECTEUR'}, telephone: '+2250711111111'));

  testWidgets('tableau de bord : estimation, pipeline et envoi des brouillons', (tester) async {
    final local = BrouillonsEnMemoire()..brouillons['b1'] = brouillonTest();
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['POST /prospects'] = (201, inscriptionJson('b1', 'SOUMISE'))
      ..reponses['POST /prospects/b1/documents'] = (200, {'id': 'd'});

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, local));
    await tester.pumpAndSettle();

    // Même en-tête que l'accueil chauffeur : bouton menu à gauche, sans titre.
    expect(find.byIcon(Icons.menu_rounded), findsOneWidget);
    expect(find.text('Mes inscriptions'), findsNothing);
    expect(find.text('4 000 FCFA'), findsOneWidget);
    expect(find.text('4 / 10 courses'), findsOneWidget);
    expect(find.text('1 dossier(s) à envoyer'), findsOneWidget);

    await tester.tap(find.byKey(const Key('bouton-envoyer-brouillons')));
    await tester.pumpAndSettle();

    expect(local.brouillons, isEmpty);
    expect(find.text('1 dossier(s) envoyé(s)'), findsOneWidget);
  });

  testWidgets('inscription : photos obligatoires puis enregistrement et envoi', (tester) async {
    tester.view.physicalSize = const Size(800, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final local = BrouillonsEnMemoire();
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains(estimation: 0))
      ..reponses['POST /prospects'] = (201, inscriptionJson('x', 'SOUMISE'));

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, local));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouvelle-inscription')));
    await tester.pumpAndSettle();

    await tester.enterText(find.byKey(const Key('champ-prenom')), 'Awa');
    await tester.enterText(find.byKey(const Key('champ-nom')), 'Koné');
    await tester.enterText(find.byKey(const Key('champ-telephone')), '0701020304');
    await tester.enterText(find.byKey(const Key('champ-permis')), 'CI 1');
    await tester.enterText(find.byKey(const Key('champ-piece')), 'CNI 1');
    for (final cle in ['date-delivrance', 'date-expiration']) {
      await tester.tap(find.byKey(Key(cle)));
      await tester.pumpAndSettle();
      await tester.tap(find.text('OK'));
      await tester.pumpAndSettle();
    }

    await tester.tap(find.byKey(const Key('bouton-enregistrer-envoyer')));
    await tester.pump();
    expect(find.textContaining('Photos manquantes'), findsOneWidget);

    for (final type in ['PERMIS', 'PIECE_IDENTITE', 'PHOTO_CHAUFFEUR']) {
      await tester.tap(find.descendant(of: find.byKey(Key('photo-$type')), matching: find.text('Prendre')));
      await tester.pumpAndSettle();
    }
    serveur.reponses['POST /prospects/${local.fichiers.keys.first.split('/')[2]}/documents'] = (200, {'id': 'd'});
    await tester.tap(find.byKey(const Key('bouton-enregistrer-envoyer')));
    await tester.pumpAndSettle();

    final post = serveur.requetes.firstWhere((r) => r.method == 'POST' && r.path == '/prospects');
    expect((post.data as Map)['telephone'], '0701020304');
    expect((post.data as Map)['appareilId'], 'appareil-test');
    expect(serveur.requetes.where((r) => r.path.endsWith('/documents')), hasLength(3));
    expect(local.brouillons, isEmpty);
  });

  testWidgets('le gestionnaire voit les signaux et valide un dossier', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, <Object>[])
      ..reponses['GET /prospects'] = (200, [inscriptionJson('i1', 'SOUMISE', signaux: ['RAFALE'])])
      ..reponses['GET /prospects/i1'] = (200, inscriptionJson('i1', 'SOUMISE', signaux: ['RAFALE']))
      ..reponses['POST /prospects/i1/validation'] = (200, inscriptionJson('i1', 'CREATION_EN_COURS'));

    await tester.pumpWidget(applicationProspection(
        serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), BrouillonsEnMemoire(),
        backoffice: true));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Inscriptions'));
    await tester.pumpAndSettle();

    expect(find.textContaining('RAFALE'), findsOneWidget);
    await tester.tap(find.text('Awa Koné'));
    await tester.pumpAndSettle();
    expect(find.text('Signaux anti-fraude'), findsOneWidget);
    expect(find.text('Commissions'), findsNothing, reason: "réservé à l'administrateur");

    await tester.tap(find.text('Valider et créer chez Yango'));
    await tester.pumpAndSettle();

    expect(serveur.requetes.any((r) => r.method == 'POST' && r.path == '/prospects/i1/validation'), isTrue);
    expect(find.text('Dossier validé'), findsOneWidget);
  });
}
