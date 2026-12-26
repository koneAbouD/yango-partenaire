import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/validation_connexion/presentation/widgets/liste_connexions_a_valider.dart';

import '../../helpers/faux_prospection.dart';
import '../../helpers/support.dart';
import '../prospection/presentation/prospection_pages_test.dart' show applicationProspection, gains;

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final prospecteur = Session.depuisJeton(jeton({'PROSPECTEUR'}, telephone: '+2250711111111'));

  Map<String, Object?> demande() => {
        'id': 'd1', 'nom': 'Awa Koné', 'telephone': '••••••••••0304', 'role': 'CHAUFFEUR', 'appareil': 'Android',
        'creeLe': DateTime.now().toUtc().toIso8601String(),
        'expireLe': DateTime.now().add(const Duration(minutes: 14)).toUtc().toIso8601String(),
      };

  /// La liste se rafraîchit seule : on avance le temps pas à pas plutôt que d'attendre un repos qui ne vient pas.
  Future<void> avancer(WidgetTester tester) async {
    for (var i = 0; i < 6; i++) {
      await tester.pump(const Duration(milliseconds: 300));
    }
  }

  testWidgets('prospecteur : bandeau sur l\'accueil, puis validation confirmée d\'une connexion', (tester) async {
    tester.view.physicalSize = const Size(800, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['GET /prospecteurs/me/demandes-connexion'] = (200, [demande()])
      ..reponses['POST /prospecteurs/me/demandes-connexion/d1/acceptation'] = (204, null);

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    expect(find.text('1 connexion à valider'), findsOneWidget);

    await tester.tap(find.byKey(const Key('bandeau-connexions-a-valider')));
    await avancer(tester);
    expect(find.text('Connexions à valider'), findsOneWidget);
    expect(find.text('Awa Koné'), findsOneWidget);
    expect(find.text('Chauffeur'), findsOneWidget);
    expect(find.textContaining('Android'), findsOneWidget);

    await tester.tap(find.byKey(const Key('valider-d1')));
    await avancer(tester);
    expect(find.textContaining('ne validez jamais une demande que vous n\'attendiez pas'), findsOneWidget);

    serveur.reponses['GET /prospecteurs/me/demandes-connexion'] = (200, <Object>[]);
    await tester.tap(find.byKey(const Key('confirmer-decision-connexion')));
    await avancer(tester);

    expect(serveur.requetes.where((r) => r.path == '/prospecteurs/me/demandes-connexion/d1/acceptation'), hasLength(1));
    expect(find.text('Connexion validée : Awa Koné peut entrer.'), findsOneWidget);
    expect(find.text('Aucune connexion à valider pour le moment'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('prospecteur : pas de bandeau sans demande', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['GET /prospecteurs/me/demandes-connexion'] = (200, <Object>[]);

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('bandeau-connexions-a-valider')), findsNothing);
  });

  testWidgets('back-office : un retour sur un ancien téléphone est signalé (ADR 0042)', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /demandes-connexion'] = (200, [{...demande(), 'motif': 'ANCIEN_TELEPHONE'}]);
    await tester.pumpWidget(ProviderScope(
      overrides: [
        dioProvider.overrideWithValue(Dio(BaseOptions(baseUrl: 'http://test'))..httpClientAdapter = serveur),
      ],
      child: const MaterialApp(home: Scaffold(body: ListeConnexionsAValider(gestion: true))),
    ));
    await avancer(tester);
    expect(find.text('Ancien téléphone : le compte est ouvert sur un autre'), findsOneWidget);

    await tester.tap(find.byKey(const Key('valider-d1')));
    await avancer(tester);
    expect(find.textContaining('son autre téléphone sera déconnecté'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('back-office : un code oublié est signalé et l\'administrateur l\'autorise (ADR 0041)', (tester) async {
    tester.view.physicalSize = const Size(390, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /demandes-connexion'] = (200, [{...demande(), 'motif': 'CODE_OUBLIE'}])
      ..reponses['POST /demandes-connexion/d1/acceptation'] = (204, null);
    await tester.pumpWidget(ProviderScope(
      overrides: [
        dioProvider.overrideWithValue(Dio(BaseOptions(baseUrl: 'http://test'))..httpClientAdapter = serveur),
      ],
      child: const MaterialApp(home: Scaffold(body: ListeConnexionsAValider(gestion: true))),
    ));
    await avancer(tester);
    expect(find.text('Code oublié : demande à en choisir un nouveau'), findsOneWidget);

    await tester.tap(find.byKey(const Key('valider-d1')));
    await avancer(tester);
    expect(find.text('Autoriser un nouveau code ?'), findsOneWidget);
    expect(find.textContaining('Appelez Awa Koné avant de valider'), findsOneWidget);

    await tester.tap(find.byKey(const Key('confirmer-decision-connexion')));
    await avancer(tester);
    expect(serveur.requetes.where((r) => r.path == '/demandes-connexion/d1/acceptation'), hasLength(1));
    expect(find.text('Awa Koné peut choisir un nouveau code.'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });
}
