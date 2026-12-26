import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/notification/presentation/providers/push_providers.dart';
import 'package:tmk_push/tmk_push.dart';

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

  testWidgets('numéro saisi deux fois, sans code d\'accès, envoyé avec la session d\'appareil, puis suivi', (tester) async {
    final serveur = await ouvrir(tester);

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
        {'nouveauTelephone': '0506070809', 'jetonAppareil': 'jeton-appareil', 'appareilId': 'tel-1'});
    expect(find.byKey(const Key('numero-en-attente')), findsOneWidget);
    expect(find.text('Nouveau numéro : •••• 08 09'), findsOneWidget);
  });

  testWidgets('demande en attente : signalée sur l\'accueil, suivie, annulable', (tester) async {
    final serveur = await ouvrir(tester, demande: _demande('EN_ATTENTE'));
    expect(find.byKey(const Key('numero-en-attente')), findsOneWidget);
    expect(find.text('Contactez votre partenaire afin qu\'il valide votre demande.'), findsOneWidget);

    serveur.reponses['DELETE $_route'] = (204, null);
    serveur.reponses['GET $_route'] = (200, _demande('ANNULEE'));
    await tester.tap(find.byKey(const Key('bouton-annuler-numero')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('feuille-annuler-numero')), findsOneWidget);
    expect(find.text('Continuez avec le 07\u00A001\u00A002\u00A003\u00A004.'), findsOneWidget);
    await tester.tap(find.text('Garder ma demande'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('feuille-annuler-numero')), findsNothing);
    expect(serveur.requetes.where((r) => r.method == 'DELETE'), isEmpty);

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

  group('refus par un administrateur', () {
    final feuille = find.byKey(const Key('feuille-refus-numero'));

    setUp(() => FlutterSecureStorage.setMockInitialValues({}));

    Future<(FauxServeur, _FauxPush)> accueil(WidgetTester tester, Map<String, Object?> demande) async {
      tester.view.physicalSize = const Size(500, 1000);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.reset);
      final serveur = FauxServeur()
        ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
        ..reponses['GET $_route'] = (200, demande);
      final push = _FauxPush();
      await tester.pumpWidget(application(serveur, chauffeur,
          surcharges: [notificationsPushProvider.overrideWithValue(push)]));
      await tester.pumpAndSettle();
      return (serveur, push);
    }

    /// Laisse la réponse du serveur arriver, puis la feuille s'ouvrir.
    Future<void> relecture(WidgetTester tester) async {
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 100));
      await tester.pumpAndSettle();
    }

    testWidgets('notification reçue application ouverte : annoncé aussitôt avec son motif, une seule fois',
        (tester) async {
      final enAttente = _demande('EN_ATTENTE');
      final (serveur, push) = await accueil(tester, enAttente);
      expect(feuille, findsNothing);

      serveur.reponses['GET $_route'] = (200, {...enAttente, 'statut': 'REFUSEE', 'motif': 'Identité non confirmée'});
      push.recuesEmises.add(const PushMessage(type: 'NOTIFICATION'));
      await relecture(tester);
      expect(feuille, findsOneWidget);
      expect(find.text('Motif : Identité non confirmée'), findsOneWidget);
      expect(find.text('Continuez avec le 07\u00A001\u00A002\u00A003\u00A004.'), findsOneWidget);

      await tester.tap(find.byKey(const Key('bouton-refus-compris')));
      await tester.pumpAndSettle();
      expect(feuille, findsNothing);
      expect(find.text('En attente'), findsNothing);

      push.recuesEmises.add(const PushMessage(type: 'NOTIFICATION'));
      await relecture(tester);
      expect(feuille, findsNothing);
    });

    testWidgets('notifications coupées : la relecture suffit, et « Refaire une demande » ouvre la page',
        (tester) async {
      final enAttente = _demande('EN_ATTENTE');
      final (serveur, _) = await accueil(tester, enAttente);
      serveur.reponses['GET $_route'] = (200, {...enAttente, 'statut': 'REFUSEE', 'motif': 'Identité non confirmée'});
      await tester.pump(const Duration(seconds: 21));
      await tester.pumpAndSettle();
      expect(feuille, findsOneWidget);

      await tester.tap(find.byKey(const Key('bouton-refaire-demande')));
      await tester.pumpAndSettle();
      expect(find.byKey(const Key('refus-precedent')), findsOneWidget);
      expect(find.byKey(const Key('bouton-demander-numero')), findsOneWidget);

      // Demande close : plus aucune relecture.
      final lectures = serveur.requetes.where((r) => r.path == _route).length;
      await tester.pump(const Duration(minutes: 1));
      expect(serveur.requetes.where((r) => r.path == _route), hasLength(lectures));
    });

    testWidgets('retour dans l\'application : le refus survenu entre-temps est annoncé', (tester) async {
      final enAttente = _demande('EN_ATTENTE');
      final (serveur, _) = await accueil(tester, enAttente);
      for (final e in [AppLifecycleState.inactive, AppLifecycleState.hidden, AppLifecycleState.paused]) {
        tester.binding.handleAppLifecycleStateChanged(e);
      }
      serveur.reponses['GET $_route'] = (200, {...enAttente, 'statut': 'REFUSEE', 'motif': 'Identité non confirmée'});
      for (final e in [AppLifecycleState.hidden, AppLifecycleState.inactive, AppLifecycleState.resumed]) {
        tester.binding.handleAppLifecycleStateChanged(e);
      }
      await relecture(tester);
      expect(feuille, findsOneWidget);
    });

    testWidgets('refus d\'une vieille demande : pas annoncé, mais le motif reste sur la page', (tester) async {
      await ouvrir(tester, demande: {
        ..._demande('REFUSEE', motif: 'Identité non confirmée'),
        'creeLe': DateTime.now().subtract(const Duration(days: 8)).toUtc().toIso8601String(),
      });
      expect(feuille, findsNothing);
      expect(find.textContaining('Identité non confirmée'), findsOneWidget);
      expect(find.byKey(const Key('bouton-demander-numero')), findsOneWidget);
    });
  });
}

class _FauxPush extends NotificationsPushInactives {
  final recuesEmises = StreamController<PushMessage>.broadcast();

  @override
  Stream<PushMessage> get recues => recuesEmises.stream;
}
