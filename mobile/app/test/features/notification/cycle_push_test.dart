import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/cibles/suivis_chauffeur.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/auth/presentation/providers/auth_controller.dart';
import 'package:partenaire/features/auth/presentation/providers/etat_auth.dart';
import 'package:partenaire/features/notification/presentation/providers/push_providers.dart';
import 'package:tmk_push/tmk_push.dart';

import '../../helpers/support.dart';

class FauxPush implements NotificationsPush {
  int attachements = 0;
  final List<String> etats = [];
  final liensEmis = StreamController<PushMessage>.broadcast();

  @override
  Future<void> attacher(PushRegistrar registrar) async => attachements++;

  @override
  Future<void> detacher() async => etats.add('detache');

  @override
  void marquerPrete() => etats.add('prete');

  @override
  void marquerVerrouillee() => etats.add('verrouillee');

  @override
  Stream<PushMessage> get liens => liensEmis.stream;

  @override
  Stream<PushMessage> get recues => const Stream.empty();
}

class RegistrarMuet implements PushRegistrar {
  @override
  Future<void> enregistrer({required String token, required String plateforme}) async {}

  @override
  Future<void> revoquer(String token) async {}
}

void main() {
  late FauxPush push;
  late ProviderContainer conteneur;
  late AuthControleurFixe auth;

  Session session(Set<String> roles, String telephone) => Session.depuisJeton(jeton(roles, telephone: telephone));

  setUp(() {
    push = FauxPush();
    conteneur = ProviderContainer(
      overrides: [
        authControllerProvider.overrideWith(() => auth = AuthControleurFixe(const NonConnecte())),
        notificationsPushProvider.overrideWithValue(push),
        pushRegistrarProvider.overrideWithValue(RegistrarMuet()),
      ],
    );
    conteneur.read(cyclePushProvider);
    conteneur.read(authControllerProvider);
  });

  tearDown(() => conteneur.dispose());

  test('session chauffeur : le téléphone est rattaché une fois, puis suit le verrou', () async {
    auth.forcer(Connecte(session({'CHAUFFEUR'}, '2250700000001')));
    auth.forcer(const Verrouille());
    auth.forcer(Connecte(session({'CHAUFFEUR'}, '2250700000001')));
    await Future<void>.delayed(Duration.zero);

    expect(push.attachements, 1);
    expect(push.etats, ['prete', 'verrouillee', 'prete']);
  });

  test('déconnexion depuis les réglages puis réouverture : le téléphone est rattaché de nouveau', () async {
    auth.forcer(Connecte(session({'CHAUFFEUR'}, '2250700000001')));
    auth.forcer(const Verrouille(volontaire: true));
    auth.forcer(Connecte(session({'CHAUFFEUR'}, '2250700000001')));
    await Future<void>.delayed(Duration.zero);

    expect(push.attachements, 2);
  });

  test('un autre chauffeur sur le même téléphone le rattache à son compte', () async {
    auth.forcer(Connecte(session({'CHAUFFEUR'}, '2250700000001')));
    auth.forcer(const NonConnecte());
    auth.forcer(Connecte(session({'CHAUFFEUR'}, '2250700000002')));
    await Future<void>.delayed(Duration.zero);

    expect(push.attachements, 2);
  });

  test('prospecteur : aucun rattachement (pas de notifications push)', () async {
    auth.forcer(Connecte(session({'PROSPECTEUR'}, '2250700000003')));
    await Future<void>.delayed(Duration.zero);

    expect(push.attachements, 0);
  });
}
