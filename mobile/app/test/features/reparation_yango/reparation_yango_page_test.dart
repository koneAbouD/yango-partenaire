import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/reparation_yango/data/repositories_impl/yango_pro_repository_impl.dart';

import '../../helpers/support.dart';

/// Réparation guidée de Yango Pro (ADR 0038), canal natif simulé.
void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  Future<List<String>> ouvrir(WidgetTester tester, {bool installe = true, bool ouvre = true, String marque = 'TECNO'}) async {
    final appels = <String>[];
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(YangoProRepositoryImpl.canal, (appel) async {
      appels.add(appel.method);
      return appel.method == 'etat' ? {'installe': installe, 'marque': marque} : ouvre;
    });
    addTearDown(() =>
        tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(YangoProRepositoryImpl.canal, null));
    tester.view.physicalSize = const Size(500, 1400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-plus')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-reparer-yango')));
    await tester.pumpAndSettle();
    return appels;
  }

  Future<void> toucher(WidgetTester tester, String cle) async {
    await tester.ensureVisible(find.byKey(Key(cle)));
    await tester.tap(find.byKey(Key(cle)));
    await tester.pumpAndSettle();
  }

  String etape(WidgetTester tester) => tester.widget<Text>(find.byKey(const Key('etape-reparation'))).data!;
  bool agirActif(WidgetTester tester) =>
      tester.widget<FilledButton>(find.byKey(const Key('bouton-agir'))).onPressed != null;

  testWidgets('cache d\'abord, puis données et réinstallation seulement si le problème continue', (tester) async {
    final appels = await ouvrir(tester);
    expect(find.byKey(const Key('feuille-plus')), findsNothing);
    expect(etape(tester), 'Vider le cache');
    // Rien d'autre n'est proposé avant d'avoir essayé.
    expect(find.byKey(const Key('bouton-toujours-bloque')), findsNothing);

    await toucher(tester, 'bouton-agir');
    await toucher(tester, 'bouton-ouvrir-yango');
    expect(appels, ['etat', 'ouvrirReglages', 'ouvrir']);

    // Effacer les données déconnecte de Yango Pro : il faut avoir le numéro sous la main.
    await toucher(tester, 'bouton-toujours-bloque');
    expect(etape(tester), 'Effacer les données');
    expect(find.textContaining('07\u00A001\u00A002\u00A003\u00A004'), findsOneWidget);
    expect(agirActif(tester), isFalse);
    await toucher(tester, 'numero-yango-confirme');
    await toucher(tester, 'bouton-agir');
    expect(appels.last, 'ouvrirReglages');

    await toucher(tester, 'bouton-toujours-bloque');
    expect(etape(tester), 'Réinstaller Yango Pro');
    expect(agirActif(tester), isFalse);
    await toucher(tester, 'numero-yango-confirme');
    await toucher(tester, 'bouton-agir');
    expect(appels.last, 'ouvrirMagasin');
    expect(find.byKey(const Key('bouton-toujours-bloque')), findsNothing);
    expect(find.textContaining('Appelez votre gestionnaire et dites'), findsOneWidget);
  });

  testWidgets('guide illustré : un geste par image, avec les mots du téléphone, au choix du chauffeur', (tester) async {
    await ouvrir(tester, marque: 'samsung');
    String geste() => tester.widget<Text>(find.byKey(const Key('geste-titre'))).data!;
    // Depuis le menu du téléphone, sans rien sauter.
    expect(find.byKey(const Key('geste-precedent')).hitTestable(), findsNothing);
    final vus = [geste()];
    while (find.byTooltip('Image suivante').evaluate().isNotEmpty) {
      await toucher(tester, 'geste-suivant');
      vus.add(geste());
    }
    expect(vus, [
      'Ouvrez le menu du téléphone',
      'Touchez « Paramètres »',
      'Touchez « Applications »',
      'Touchez « Yango Pro »',
      'Touchez « Stockage »',
      'Touchez « Vider le cache »',
      'C\'est fait : le cache est à 0',
    ]);

    // Écrans différents de ceux de son téléphone : il change de modèle et repart du début.
    await tester.ensureVisible(find.text('Autre Android'));
    await tester.tap(find.text('Autre Android'));
    await tester.pumpAndSettle();
    expect(geste(), 'Ouvrez le menu du téléphone');

    // Le bouton saute le chemin : le guide reprend à l'écran ouvert.
    expect(find.textContaining('directement l\'image 6'), findsOneWidget);
    await toucher(tester, 'bouton-agir');
    expect(geste(), 'Touchez « Espace de stockage et cache »');
  });

  testWidgets('chemin suivi à la main : « C\'est fait » suffit, sans ouvrir les réglages d\'ici', (tester) async {
    final appels = await ouvrir(tester);
    await toucher(tester, 'bouton-fait');
    expect(appels, ['etat']);
    await toucher(tester, 'bouton-toujours-bloque');
    // Effacer les données : la confirmation du numéro reste obligatoire.
    expect(tester.widget<TextButton>(find.byKey(const Key('bouton-fait'))).onPressed, isNull);
  });

  testWidgets('petit téléphone, grands caractères : rien ne déborde, à chaque étape', (tester) async {
    await ouvrir(tester);
    tester.view.physicalSize = const Size(320, 568);
    tester.platformDispatcher.textScaleFactorTestValue = 1.5;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await tester.pumpAndSettle();
    for (var i = 0; i < 2; i++) {
      if (i > 0) await toucher(tester, 'numero-yango-confirme');
      await toucher(tester, 'bouton-agir');
      expect(tester.takeException(), isNull);
      await toucher(tester, 'bouton-toujours-bloque');
      expect(tester.takeException(), isNull);
    }
    expect(etape(tester), 'Réinstaller Yango Pro');
  });

  testWidgets('réglages impossibles à ouvrir : chemin à suivre indiqué, l\'étape n\'est pas passée', (tester) async {
    await ouvrir(tester, ouvre: false);
    await toucher(tester, 'bouton-agir');
    expect(find.textContaining('Ouvrez vous-même les réglages'), findsOneWidget);
    expect(find.byKey(const Key('bouton-ouvrir-yango')), findsNothing);
  });

  testWidgets('Yango Pro absente : installation proposée', (tester) async {
    final appels = await ouvrir(tester, installe: false);
    expect(find.byKey(const Key('etape-reparation')), findsNothing);
    await toucher(tester, 'bouton-installer-yango');
    expect(appels, contains('ouvrirMagasin'));
  });

  testWidgets('iPhone : seulement la réinstallation', (tester) async {
    await ouvrir(tester);
    expect(etape(tester), 'Réinstaller Yango Pro');
    expect(find.text('Ouvrir l\'App Store'), findsOneWidget);
    expect(find.textContaining('cache'), findsNothing);
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));
}
