import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  testWidgets('accueil : crédit disponible, dette et retenue automatique', (tester) async {
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());

    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    expect(find.text('Bonjour Awa Koné'), findsOneWidget);
    // En-tête : ni titre ni notifications, seulement le bouton menu (trois traits) à gauche.
    expect(find.text('Mon compte'), findsNothing);
    expect(find.byIcon(Icons.notifications_outlined), findsNothing);
    expect(find.byIcon(Icons.menu_rounded), findsOneWidget);
    expect(tester.getCenter(find.byKey(const Key('entete-menu'))).dx,
        lessThan(tester.view.physicalSize.width / tester.view.devicePixelRatio / 2));
    expect(find.byKey(const Key('credit-disponible')), findsOneWidget);
    // Tableau de bord : niveau en pastille d'en-tête, raccourcis en grille.
    expect(find.byKey(const Key('entete-niveau')), findsOneWidget);
    for (final cle in ['bouton-rembourser', 'bouton-historique', 'bouton-fidelite', 'carte-vehicule']) {
      expect(find.byKey(Key(cle)), findsOneWidget);
    }
    expect(find.text('6 000 FCFA'), findsOneWidget);
    expect(find.textContaining('Retenue automatique active'), findsOneWidget);
    expect(tester.widget<FilledButton>(find.byKey(const Key('bouton-recharge'))).onPressed, isNotNull);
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
    expect(find.text('Bonjour Awa Koné'), findsOneWidget);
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
