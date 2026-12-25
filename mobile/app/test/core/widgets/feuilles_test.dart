import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/theme/app_theme.dart';
import 'package:partenaire/core/widgets/actions.dart';
import 'package:partenaire/core/widgets/dialogue_gestion.dart';
import 'package:partenaire/core/widgets/ui_premium.dart';

/// Style commun des fenêtres : feuille du bas sur téléphone, fenêtre centrée sur grand écran.
void main() {
  Future<void> ouvrir(WidgetTester tester, Size taille, Future<void> Function(BuildContext) action) async {
    tester.view.physicalSize = taille;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(MaterialApp(
      theme: AppTheme.clair(),
      home: Scaffold(
        body: Builder(builder: (c) => Center(child: TextButton(onPressed: () => action(c), child: const Text('Ouvrir')))),
      ),
    ));
    await tester.tap(find.text('Ouvrir'));
    await tester.pumpAndSettle();
  }

  const telephone = Size(360, 700);
  const ordinateur = Size(1280, 800);

  for (final (nom, taille, bas) in [('téléphone', telephone, true), ('grand écran', ordinateur, false)]) {
    testWidgets('confirmation sur $nom : confirmer rend vrai, renoncer ou toucher à côté rend faux', (tester) async {
      final reponses = <bool>[];
      Future<void> demander(BuildContext c) async => reponses.add(await confirmerPremium(c,
          titre: 'Se déconnecter ?', icone: Icons.lock, sujet: 'Sujet', detail: 'Détail', action: 'Confirmer'));

      await ouvrir(tester, taille, demander);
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

    testWidgets('fenêtre de saisie sur $nom : toucher à côté ne ferme pas, la croix ferme', (tester) async {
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
                  )));
      expect(find.byType(BottomSheet), bas ? findsOneWidget : findsNothing);
      expect(find.text('Pour Awa'), findsOneWidget);
      await tester.tapAt(const Offset(10, 10));
      await tester.pumpAndSettle();
      expect(find.text('Affecter un véhicule'), findsOneWidget);
      await tester.tap(find.byTooltip('Fermer'));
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
}
