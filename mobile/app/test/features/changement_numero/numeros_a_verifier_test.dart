import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../helpers/support.dart';

/// Vérification des changements de numéro au back-office (ADR 0037).
void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  FauxServeur serveur() => FauxServeur()
    ..reponses['GET /changements-numero'] = (200, [
      {
        'id': 'd1', 'chauffeurId': 'c1', 'nom': 'Awa Koné', 'ancienTelephone': '+2250701020304',
        'origine': 'APPLICATION', 'prospecteur': true, 'enCours': false,
        'creeLe': DateTime.now().subtract(const Duration(hours: 1)).toUtc().toIso8601String(),
        'expireLe': DateTime.now().add(const Duration(hours: 23)).toUtc().toIso8601String(),
        'essaisRestants': 5,
      },
    ])
    ..reponses['POST /changements-numero/d1/acceptation'] = (204, null)
    ..reponses['POST /changements-numero/d1/refus'] = (204, null);

  Future<void> ouvrir(WidgetTester tester, FauxServeur serveur, Set<String> roles) async {
    tester.view.physicalSize = const Size(1280, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton(roles)), backoffice: true));
    await tester.pumpAndSettle();
  }

  Future<void> ouvrirNumeros(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('tache-numeros')));
    await tester.pumpAndSettle();
  }

  bool accepterActif(WidgetTester tester) => tester
      .widget<FilledButton>(
          find.descendant(of: find.byKey(const Key('bouton-accepter-numero')), matching: find.byType(FilledButton)))
      .enabled;

  testWidgets('ancien numéro confirmé et numéro dicté : accepté', (tester) async {
    final s = serveur();
    await ouvrir(tester, s, {'GESTIONNAIRE'});
    await ouvrirNumeros(tester);
    expect(find.text('Numéro actuel : 07 01 02 03 04'), findsOneWidget);

    await tester.tap(find.byKey(const Key('verifier-numero-d1')));
    await tester.pumpAndSettle();
    expect(accepterActif(tester), isFalse);
    await tester.tap(find.byKey(const Key('ancien-confirme')));
    await tester.enterText(find.byKey(const Key('numero-dicte')), '0506070809');
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-accepter-numero')));
    await tester.pumpAndSettle();

    expect(s.requetes.lastWhere((r) => r.method == 'POST').data, {
      'ancienNumero': 'CONFIRME', 'identiteVerifiee': false, 'motif': null, 'numeroDicte': '0506070809',
    });
    expect(find.byKey(const Key('bouton-accepter-numero')), findsNothing);
  });

  testWidgets('injoignable : identité et motif exigés ; numéro différent, refus affiché', (tester) async {
    final s = serveur()
      ..reponses['POST /changements-numero/d1/acceptation'] =
          (422, {'code': 'NUMERO_NON_CONFORME', 'detail': 'Ce numéro n\'est pas celui de la demande.'});
    await ouvrir(tester, s, {'ADMIN'});
    await ouvrirNumeros(tester);
    await tester.tap(find.byKey(const Key('verifier-numero-d1')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('ancien-injoignable')));
    await tester.enterText(find.byKey(const Key('numero-dicte')), '0506070808');
    await tester.pumpAndSettle();
    expect(accepterActif(tester), isFalse);
    await tester.enterText(find.byKey(const Key('motif-injoignable')), 'Puce perdue');
    await tester.pumpAndSettle();
    expect(accepterActif(tester), isFalse);
    await tester.tap(find.byKey(const Key('identite-verifiee')));
    await tester.pumpAndSettle();
    expect(accepterActif(tester), isTrue);
    await tester.tap(find.byKey(const Key('bouton-accepter-numero')));
    await tester.pumpAndSettle();
    expect(find.text('Ce numéro n\'est pas celui de la demande.'), findsOneWidget);
  });

  testWidgets('refus : motif obligatoire, transmis', (tester) async {
    final s = serveur();
    await ouvrir(tester, s, {'GESTIONNAIRE'});
    await ouvrirNumeros(tester);
    await tester.tap(find.byKey(const Key('refuser-numero-d1')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('motif-refus-numero')), 'Il n\'a rien demandé');
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-refuser-numero')));
    await tester.pumpAndSettle();
    expect(s.requetes.lastWhere((r) => r.method == 'POST').data, {'motif': 'Il n\'a rien demandé'});
  });

  testWidgets('demande créée par soi : vérification laissée à un autre, refus possible', (tester) async {
    final s = serveur();
    final (_, corps) = s.reponses['GET /changements-numero']!;
    ((corps as List).first as Map)
      ..['origine'] = 'GESTION'
      ..['secondePersonneRequise'] = true;
    await ouvrir(tester, s, {'GESTIONNAIRE'});
    await ouvrirNumeros(tester);
    expect(find.text('Votre demande : une autre personne doit la vérifier'), findsOneWidget);
    expect(
        tester
            .widget<FilledButton>(find.descendant(
                of: find.byKey(const Key('numero-d1')), matching: find.bySubtype<FilledButton>()))
            .enabled,
        isFalse);
    await tester.tap(find.byKey(const Key('refuser-numero-d1')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('motif-refus-numero')), findsOneWidget);
  });

  testWidgets('superviseur : ni menu, ni file, ni appel', (tester) async {
    final s = serveur();
    await ouvrir(tester, s, {'SUPERVISEUR'});
    expect(find.byKey(const Key('tache-numeros')), findsNothing);
    expect(find.text('Numéros'), findsNothing);
    expect(s.requetes.where((r) => r.path == '/changements-numero'), isEmpty);
  });
}
