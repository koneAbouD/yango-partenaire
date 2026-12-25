import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../helpers/support.dart';

const _route = '/chauffeurs/moi/changement-numero';

Map<String, Object?> _demande(String statut, {String? motif}) => {
      'statut': statut,
      'nouveauTelephoneMasque': '••••••••••0809',
      'creeLe': DateTime.now().toUtc().toIso8601String(),
      'expireLe': DateTime.now().add(const Duration(hours: 24)).toUtc().toIso8601String(),
      'motif': motif,
    };

/// Changement de numéro côté chauffeur (ADR 0037).
void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  Future<FauxServeur> ouvrir(WidgetTester tester, {Map<String, Object?>? demande}) async {
    tester.view.physicalSize = const Size(500, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET $_route'] = demande == null ? (204, null) : (200, demande);
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.byKey(const Key('bouton-changer-numero')));
    await tester.tap(find.byKey(const Key('bouton-changer-numero')));
    await tester.pumpAndSettle();
    return serveur;
  }

  Future<void> code(WidgetTester tester, String chiffres) async {
    for (final c in chiffres.split('')) {
      await tester.tap(find.text(c).last);
      await tester.pump();
    }
    await tester.pumpAndSettle();
  }

  testWidgets('le code d\'accès est exigé ; faux, il n\'ouvre rien', (tester) async {
    await ouvrir(tester);
    await code(tester, '11111');

    expect(find.text('Code incorrect. 4 essais restants.'), findsOneWidget);
    expect(find.byKey(const Key('champ-nouveau-numero')), findsNothing);
  });

  testWidgets('numéro saisi deux fois, envoyé avec la preuve du code, puis suivi', (tester) async {
    final serveur = await ouvrir(tester);
    await code(tester, AuthControleurFixe.codeJuste);

    Future<void> saisir(String nouveau, String confirmation) async {
      await tester.enterText(find.byKey(const Key('champ-nouveau-numero')), nouveau);
      await tester.enterText(find.byKey(const Key('champ-confirmation-numero')), confirmation);
      await tester.ensureVisible(find.byKey(const Key('bouton-demander-numero')));
      await tester.tap(find.byKey(const Key('bouton-demander-numero')));
      await tester.pumpAndSettle();
    }

    await saisir('0701020304', '0701020304');
    expect(find.text('C\'est déjà votre numéro'), findsOneWidget);
    await saisir('0506070809', '0506070808');
    expect(find.text('Les deux numéros ne sont pas identiques'), findsOneWidget);
    expect(serveur.requetes.where((r) => r.method == 'POST'), isEmpty);

    // Refus du serveur : message affiché, saisie gardée.
    serveur.reponses['POST $_route'] =
        (422, {'code': 'NUMERO_DEJA_UTILISE', 'detail': 'Ce numéro est déjà utilisé.'});
    await saisir('0506070809', '0506070809');
    expect(find.text('Ce numéro est déjà utilisé.'), findsOneWidget);

    serveur.reponses['POST $_route'] = (201, _demande('EN_ATTENTE'));
    serveur.reponses['GET $_route'] = (200, _demande('EN_ATTENTE'));
    await saisir('0506070809', '0506070809');

    expect(serveur.requetes.lastWhere((r) => r.method == 'POST').data,
        {'nouveauTelephone': '0506070809', 'jetonAppareil': 'jeton-coffre', 'appareilId': 'tel-1'});
    expect(find.byKey(const Key('numero-en-attente')), findsOneWidget);
    expect(find.text('Nouveau numéro : •••• 08 09'), findsOneWidget);
  });

  testWidgets('demande en attente : signalée sur l\'accueil, suivie sans code, annulable', (tester) async {
    final serveur = await ouvrir(tester, demande: _demande('EN_ATTENTE'));
    expect(find.byKey(const Key('numero-en-attente')), findsOneWidget);

    serveur.reponses['DELETE $_route'] = (204, null);
    serveur.reponses['GET $_route'] = (200, _demande('ANNULEE'));
    await tester.tap(find.byKey(const Key('bouton-annuler-numero')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-confirmer-annulation')));
    await tester.pumpAndSettle();

    expect(serveur.requetes.where((r) => r.method == 'DELETE'), hasLength(1));
    expect(find.byKey(const Key('entete-menu')), findsOneWidget);
    expect(find.text('En attente'), findsNothing);
    expect(find.text('Changer de numéro'), findsOneWidget);
  });

  testWidgets('accueil : bulle « En attente » tant que la demande est ouverte', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET $_route'] = (200, _demande('EN_ATTENTE'));
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    expect(find.descendant(of: find.byKey(const Key('carte-numero')), matching: find.text('En attente')),
        findsOneWidget);
    expect(find.text('Suivre ma demande'), findsOneWidget);
  });

  testWidgets('demande en cours de changement : plus d\'annulation possible', (tester) async {
    await ouvrir(tester, demande: _demande('EN_COURS'));
    expect(find.byKey(const Key('numero-en-attente')), findsOneWidget);
    expect(find.byKey(const Key('bouton-annuler-numero')), findsNothing);
  });

  testWidgets('dernière demande refusée : motif montré, nouvelle demande possible', (tester) async {
    await ouvrir(tester, demande: _demande('REFUSEE', motif: 'Identité non confirmée'));
    await code(tester, AuthControleurFixe.codeJuste);
    expect(find.textContaining('Identité non confirmée'), findsOneWidget);
    expect(find.byKey(const Key('bouton-demander-numero')), findsOneWidget);
  });
}
