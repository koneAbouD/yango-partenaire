import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  testWidgets('accueil : solde Yango, dette et échéance', (tester) async {
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Bonjour Awa KONÉ'), findsOneWidget);
    // En-tête : ni titre ni notifications, seulement le bouton menu (trois traits) à gauche.
    expect(find.text('Mon compte'), findsNothing);
    expect(find.byIcon(Icons.notifications_outlined), findsNothing);
    expect(find.byIcon(Icons.menu_rounded), findsOneWidget);
    expect(tester.getCenter(find.byKey(const Key('entete-menu'))).dx,
        lessThan(tester.view.physicalSize.width / tester.view.devicePixelRatio / 2));
    expect(find.text('Solde Yango'), findsOneWidget);
    expect(tester.widget<Text>(find.byKey(const Key('solde-yango'))).data, '1 500 FCFA');
    expect(find.textContaining('Crédit disponible'), findsNothing);
    // Tableau de bord : niveau en pastille d'en-tête, raccourcis en grille.
    expect(find.byKey(const Key('entete-niveau')), findsOneWidget);
    for (final cle in ['carte-vehicule', 'carte-numero', 'bouton-reparer-yango', 'bouton-plus']) {
      expect(find.byKey(Key(cle)), findsOneWidget);
    }
    expect(find.textContaining('Plafond'), findsNothing);
    expect(find.text('RACCOURCIS'), findsNothing);
    // Ligne 1 : véhicule puis numéro ; ligne 2 : réparation de Yango Pro puis « Plus ».
    Offset coin(String cle) => tester.getTopLeft(find.byKey(Key(cle)));
    expect(coin('carte-vehicule').dy, coin('carte-numero').dy);
    expect(coin('carte-vehicule').dx, lessThan(coin('carte-numero').dx));
    expect(coin('bouton-reparer-yango').dy, greaterThan(coin('carte-vehicule').dy));
    expect(coin('bouton-reparer-yango').dx, coin('carte-vehicule').dx);
    expect(coin('bouton-plus').dx, coin('carte-numero').dx);
    // Le numéro n'est montré qu'en partie.
    expect(find.text('•••• 03 04'), findsOneWidget);
    expect(find.text('Changer de numéro'), findsOneWidget);
    expect(find.text('6 000 FCFA'), findsNothing);
    expect(find.textContaining('Prochaine échéance'), findsOneWidget);
    expect(find.textContaining('Retenue'), findsNothing);
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-recharge'))).onPressed, isNotNull);
  });

  testWidgets('accueil : « Plus » ouvre fidélité et remboursement, grisés et sans effet au toucher', (tester) async {
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('bouton-fidelite')), findsNothing);

    await tester.ensureVisible(find.byKey(const Key('bouton-plus')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-plus')));
    await tester.pumpAndSettle();

    expect(find.descendant(of: find.byKey(const Key('feuille-plus')), matching: find.text('Autres services')),
        findsOneWidget);
    for (final cle in ['bouton-fidelite', 'bouton-rembourser']) {
      final bouton = find.byKey(Key(cle));
      expect(find.descendant(of: bouton, matching: find.text('Bientôt')), findsOneWidget);
      await tester.tap(bouton);
      await tester.pumpAndSettle();
      expect(find.byKey(const Key('feuille-plus')), findsOneWidget);
      expect(find.byKey(const Key('entete-retour')), findsNothing);
    }

    // Toucher à côté referme la popup.
    await tester.tapAt(const Offset(20, 20));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('feuille-plus')), findsNothing);
    expect(find.byKey(const Key('entete-menu')), findsOneWidget);

    // L'historique s'ouvre depuis « Plus », qui se referme.
    await tester.tap(find.byKey(const Key('bouton-plus')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-historique')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('feuille-plus')), findsNothing);
    expect(find.byKey(const Key('entete-retour')), findsOneWidget);
    expect(serveur.requetes.map((r) => r.path), contains('/chauffeurs/moi/historique'));
  });

  testWidgets('accueil : véhicule du chauffeur affiché', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/vehicule'] =
          (200, {'immatriculation': '1234AB01', 'marque': 'Toyota', 'modele': 'Corolla'});

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('carte-vehicule')), findsOneWidget);
    expect(find.text('Toyota Corolla'), findsOneWidget);
    expect(find.text('1234AB01'), findsOneWidget);
    expect(find.text('Changer de véhicule'), findsOneWidget);
  });

  testWidgets('accueil : chauffeur sans véhicule (204)', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /chauffeurs/moi/vehicule'] = (204, null);

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Aucun véhicule'), findsOneWidget);
    expect(find.text('Ajouter un véhicule'), findsOneWidget);
    expect(find.text('Bonjour Awa KONÉ'), findsOneWidget);
  });

  testWidgets('accueil : solde Yango pas encore connu, recharge toujours possible', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, {...situation(), 'soldeYango': null});

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(tester.widget<Text>(find.byKey(const Key('solde-yango'))).data, '—');
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-recharge'))).onPressed, isNotNull);
  });

  testWidgets('accueil : recharge impossible quand le chauffeur est bloqué', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] =
          (200, situation(blocages: ['échéance en retard de plus de 3 jours']));

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Nouvelles recharges bloquées'), findsOneWidget);
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-recharge'))).onPressed, isNull);
  });

  testWidgets('une erreur serveur est affichée avec « Réessayer »', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] =
          (422, {'code': 'PROFIL_CHAUFFEUR_INTROUVABLE', 'detail': 'Aucun chauffeur du parc ne correspond à ce compte'});

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Aucun chauffeur du parc ne correspond à ce compte'), findsOneWidget);
    expect(find.text('Réessayer'), findsOneWidget);
  });
}
