import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/theme/app_theme.dart';
import 'package:partenaire/core/widgets/actions.dart';
import 'package:partenaire/core/widgets/dialogue_gestion.dart';
import 'package:partenaire/core/widgets/tuile_raccourci.dart';
import 'package:partenaire/core/widgets/ui_premium.dart';

/// Style commun des fenêtres : feuille du bas sur téléphone, fenêtre centrée sur grand écran.
void main() {
  Future<void> ouvrir(WidgetTester tester, Size taille, Future<void> Function(BuildContext) action,
      {TargetPlatform plateforme = TargetPlatform.android}) async {
    tester.view.physicalSize = taille;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(MaterialApp(
      theme: AppTheme.clair().copyWith(platform: plateforme),
      home: Scaffold(
        body: Builder(builder: (c) => Center(child: TextButton(onPressed: () => action(c), child: const Text('Ouvrir')))),
      ),
    ));
    await tester.tap(find.text('Ouvrir'));
    await tester.pumpAndSettle();
  }

  const telephone = Size(360, 700);
  const ordinateur = Size(1280, 800);

  for (final (nom, taille, plateforme, bas) in [
    ('téléphone', telephone, TargetPlatform.android, true),
    ('téléphone couché ou tablette', const Size(900, 700), TargetPlatform.android, true),
    ('ordinateur', ordinateur, TargetPlatform.macOS, false),
  ]) {
    testWidgets('confirmation sur $nom : confirmer rend vrai, renoncer ou toucher à côté rend faux', (tester) async {
      final reponses = <bool>[];
      Future<void> demander(BuildContext c) async => reponses.add(await confirmerPremium(c,
          titre: 'Se déconnecter ?', icone: Icons.lock, sujet: 'Sujet', detail: 'Détail', action: 'Confirmer'));

      await ouvrir(tester, taille, demander, plateforme: plateforme);
      expect(find.byType(BottomSheet), bas ? findsOneWidget : findsNothing);
      expect(find.byType(Dialog), bas ? findsNothing : findsOneWidget);
      await tester.tap(find.text('Confirmer'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Ouvrir'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Annuler'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Ouvrir'));
      await tester.pumpAndSettle();
      await tester.tapAt(const Offset(10, 10));
      await tester.pumpAndSettle();
      expect(reponses, [true, false, false]);
    });

    testWidgets('fenêtre de saisie sur $nom : toucher à côté ne ferme pas, glisser ou la croix ferme', (tester) async {
      await ouvrir(
          tester,
          taille,
          (c) => ouvrirDialogueGestion<void>(
              c,
              (d) => DialogueGestion(
                    icone: Icons.pin_outlined,
                    titre: 'Affecter un véhicule',
                    sousTitre: 'Pour Awa',
                    actions: [
                      TextButton(onPressed: () => Navigator.pop(d), child: const Text('Annuler')),
                      BoutonDialogue(libelle: 'Affecter', icone: Icons.check_rounded, onPressed: () {}),
                    ],
                    child: const TextField(),
                  )),
          plateforme: plateforme);
      expect(find.byType(BottomSheet), bas ? findsOneWidget : findsNothing);
      expect(find.text('Pour Awa'), findsOneWidget);
      await tester.tapAt(const Offset(10, 10));
      await tester.pumpAndSettle();
      expect(find.text('Affecter un véhicule'), findsOneWidget);
      if (bas) {
        await tester.drag(find.text('Affecter un véhicule'), const Offset(0, 500));
      } else {
        await tester.tap(find.byTooltip('Fermer'));
      }
      await tester.pumpAndSettle();
      expect(find.text('Affecter un véhicule'), findsNothing);
    });
  }

  testWidgets('motif sur téléphone, clavier ouvert : les boutons restent au-dessus du clavier', (tester) async {
    String? motif;
    await ouvrir(tester, telephone,
        (c) async => motif = await demanderTexte(c, titre: 'Rejeter le dossier', libelle: 'Motif'));
    tester.view.viewInsets = const FakeViewPadding(bottom: 300);
    await tester.pumpAndSettle();
    expect(tester.getBottomLeft(find.text('Annuler')).dy, lessThan(400));

    // Un motif vide n'est pas accepté.
    await tester.tap(find.text('Confirmer'));
    await tester.pumpAndSettle();
    expect(find.text('Rejeter le dossier'), findsOneWidget);
    await tester.enterText(find.byType(TextField), 'Photo illisible');
    await tester.tap(find.text('Confirmer'));
    await tester.pumpAndSettle();
    expect(motif, 'Photo illisible');
  });

  for (final nombre in [2, 3, 5]) {
    testWidgets('$nombre boutons : le premier ${nombre.isOdd ? 'prend toute la largeur' : 'reste en tuile'}', (tester) async {
      var touche = 0;
      await ouvrir(
          tester,
          telephone,
          (c) => ouvrirFeuillePremium<void>(c, cle: const Key('f'), titre: 'Choix', contenu: (_) => [
                GrilleTuiles(tuiles: [
                  for (var i = 0; i < nombre; i++)
                    TuileRaccourci(key: Key('t$i'), icone: Icons.add, titre: 'Bouton $i', onTap: () => touche += i + 1),
                ]),
              ]));
      final largeurs = [for (var i = 0; i < nombre; i++) tester.getSize(find.byKey(Key('t$i'))).width];
      expect(largeurs.first, nombre.isOdd ? 328 : 159);
      expect(largeurs.skip(1), everyElement(159));
      await tester.tap(find.byKey(const Key('t0')));
      expect(touche, 1);
    });
  }
}
