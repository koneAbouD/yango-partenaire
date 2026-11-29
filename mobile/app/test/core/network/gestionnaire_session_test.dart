import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/network/gestionnaire_session.dart';

/// Verrouillage après une absence (ADR 0029) : délai de grâce pour un aller-retour vers une autre application.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late DateTime maintenant;
  late GestionnaireSession session;
  late List<RaisonVerrouillage> verrous;

  setUp(() {
    maintenant = DateTime(2026, 11, 29, 8);
    verrous = [];
    session = GestionnaireSession(rafraichir: () async => true, horloge: () => maintenant);
    session.verrouillages.listen(verrous.add);
    session.demarrer();
  });

  tearDown(() => session.arreter());

  Future<void> quitterPuisRevenir(Duration absence) async {
    session.didChangeAppLifecycleState(AppLifecycleState.inactive);
    session.didChangeAppLifecycleState(AppLifecycleState.hidden);
    session.didChangeAppLifecycleState(AppLifecycleState.paused);
    maintenant = maintenant.add(absence);
    session.didChangeAppLifecycleState(AppLifecycleState.resumed);
    await Future<void>.delayed(Duration.zero);
  }

  test('un aller-retour bref vers une autre application ne redemande pas le code', () async {
    await quitterPuisRevenir(const Duration(seconds: 90));

    expect(verrous, isEmpty);
    expect(session.demarre, isTrue);
  });

  test('une absence plus longue que le délai de grâce verrouille au retour', () async {
    await quitterPuisRevenir(const Duration(minutes: 3));

    expect(verrous, [RaisonVerrouillage.arrierePlan]);
    expect(session.demarre, isFalse);
  });

  test('une sortie voulue garde son propre délai', () async {
    final photo = session.sortieAttendue(() async {
      await quitterPuisRevenir(const Duration(minutes: 5));
    });
    await photo;

    expect(verrous, isEmpty);
  });
}
