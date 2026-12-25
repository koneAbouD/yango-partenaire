import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:fpdart/fpdart.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/error/failure.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/jetons.dart';
import 'package:partenaire/features/auth/domain/entities/resultat_connexion.dart';
import 'package:partenaire/features/auth/domain/repositories/auth_repository.dart';
import 'package:partenaire/features/auth/presentation/providers/auth_controller.dart';
import 'package:partenaire/features/auth/presentation/providers/etat_auth.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../helpers/support.dart';

/// Serveur d'authentification simulé : la réouverture renvoie ce que le test a prévu.
class FauxDepot implements AuthRepository {
  final presentes = <String>[];
  Either<Failure, Jetons> Function(String jeton) reouverture = (_) => const Left(NetworkFailure());

  static Jetons jetons(String appareil) =>
      Jetons(jetonAcces: jeton({'CHAUFFEUR'}), jetonRafraichissement: 'kc', expireDans: 300, jetonAppareil: appareil);

  @override
  Future<Either<Failure, ResultatConnexion>> connecterParTelephone(String t, String a, String l) async =>
      Right(SessionOuverte(jetons('j0')));

  @override
  Future<Either<Failure, Jetons>> rouvrirSurAppareil(String jetonAppareil, String appareilId) async {
    presentes.add(jetonAppareil);
    return reouverture(jetonAppareil);
  }

  @override
  Future<Either<Failure, Jetons>> rafraichir(String j) async => Right(jetons('inutile'));

  @override
  Future<Either<Failure, Unit>> deconnecter(String j, {String? jetonAppareil}) async => const Right(unit);

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}

/// Déverrouillage par code (ADR 0029) : le coffre garde le jeton d'appareil, une panne réseau ne déconnecte pas.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late FauxDepot depot;
  late ProviderContainer conteneur;
  AuthController auth() => conteneur.read(authControllerProvider.notifier);
  EtatAuth etat() => conteneur.read(authControllerProvider);

  setUp(() async {
    FlutterSecureStorage.setMockInitialValues({});
    depot = FauxDepot();
    conteneur = ProviderContainer(overrides: [
      configProvider.overrideWithValue(const Config(apiUrl: 'http://test', codeAcces: true)),
      authRepositoryProvider.overrideWithValue(depot),
      pinServiceProvider.overrideWithValue(PinService(PinStore(InMemoryKeyValueStore()))),
    ]);
    conteneur.read(authControllerProvider);
    await Future<void>.delayed(Duration.zero);
    await auth().connecterParTelephone('0700000000');
    expect(await auth().configurerCode('27394'), isNull);
    await auth().verrouiller();
  });

  tearDown(() => conteneur.dispose());

  test('le code rouvre la session avec le jeton d\'appareil, qui tourne à chaque fois', () async {
    depot.reouverture = (j) => Right(FauxDepot.jetons(j == 'j0' ? 'j1' : 'j2'));

    expect(await auth().deverrouiller('27394'), isA<Deverrouille>());
    expect(etat(), isA<Connecte>());
    await auth().verrouiller();
    expect(await auth().deverrouiller('27394'), isA<Deverrouille>());

    expect(depot.presentes, ['j0', 'j1']);
  });

  test('serveur injoignable : la session reste sous clé et le code resservira', () async {
    expect(await auth().deverrouiller('27394'), isA<HorsLigne>());
    expect(etat(), isA<Verrouille>());

    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    expect(await auth().deverrouiller('27394'), isA<Deverrouille>());
    expect(depot.presentes, ['j0', 'j0']);
  });

  test('session fermée par le serveur : reconnexion demandée', () async {
    depot.reouverture = (_) => const Left(AuthFailure('Votre session sur ce téléphone a pris fin. Reconnectez-vous.'));

    expect(await auth().deverrouiller('27394'), isA<ReconnexionRequise>());
    expect(etat(), isA<NonConnecte>());
    expect((etat() as NonConnecte).message, contains('pris fin'));
  });

  test('une action sensible redemande le code et prouve la saisie par le jeton du coffre (ADR 0037)', () async {
    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    await auth().deverrouiller('27394');

    final (issue, refusee) = await auth().prouverCode('11111');
    expect(issue, isA<CodeFaux>());
    expect(refusee, isNull);

    final (_, preuve) = await auth().prouverCode('27394');
    expect(preuve!.jetonAppareil, 'j1');
    expect(preuve.appareilId, isNotEmpty);
    // Aucun appel au serveur, et la session reste ouverte.
    expect(depot.presentes, ['j0']);
    expect(etat(), isA<Connecte>());
  });

  test('numéro changé : session fermée, le message est montré à la connexion', () async {
    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    await auth().deverrouiller('27394');
    await auth().numeroChange('Votre numéro a été changé.');
    expect((etat() as NonConnecte).message, 'Votre numéro a été changé.');
    expect(await conteneur.read(stockageJetonsProvider).jetonAppareil(), isNull);
  });
}
