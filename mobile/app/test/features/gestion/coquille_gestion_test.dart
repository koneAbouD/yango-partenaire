import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../helpers/support.dart';

/// Coquille du back-office : accueil « Aujourd'hui », recherche globale, barre d'onglets sur téléphone.
void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  void ecran(WidgetTester tester, Size taille) {
    tester.view.physicalSize = taille;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
  }

  testWidgets('Ctrl K ouvre la recherche ; Entrée ouvre la page trouvée', (tester) async {
    ecran(tester, const Size(1400, 900));
    final serveur = FauxServeur()..reponses['GET /avances'] = (200, <Object>[]);
    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
    await tester.pumpAndSettle();
    expect(find.text('Tout est à jour. Rien n\'attend de décision.'), findsOneWidget);

    await tester.sendKeyDownEvent(LogicalKeyboardKey.controlLeft);
    await tester.sendKeyEvent(LogicalKeyboardKey.keyK);
    await tester.sendKeyUpEvent(LogicalKeyboardKey.controlLeft);
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('recherche-globale-saisie')), 'recouvrem');
    await tester.pump(const Duration(milliseconds: 300));
    await tester.testTextInput.receiveAction(TextInputAction.done);
    await tester.pumpAndSettle();

    expect(find.text('Dettes en retard : relancer, encaisser, contentieux'), findsOneWidget);
    expect(find.text('Tableau de bord'), findsNothing, reason: "réservé à l'administrateur");
  });

  testWidgets('sur téléphone : barre d\'onglets en bas, domaines au-delà de quatre sous « Plus »', (tester) async {
    ecran(tester, const Size(400, 800));
    final serveur = FauxServeur()..reponses['GET /avances'] = (200, <Object>[]);
    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'ADMIN'})), backoffice: true));
    await tester.pumpAndSettle();

    expect(find.byType(NavigationBar), findsOneWidget);
    await tester.tap(find.text('Plus'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Pilotage'));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('onglet-/gestion/yango')), findsOneWidget);
  });
}
