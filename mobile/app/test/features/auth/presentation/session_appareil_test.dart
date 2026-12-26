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
  final codesOublies = <bool>[];
  bool acceptee = false;
  Failure? refusRafraichissement;
  static final demandeCode = DemandeValidation(
      demandeId: 'd1', jetonSuivi: 's', parGestion: true, codeOublie: true, expireLe: DateTime(2100));
  Either<Failure, Jetons> Function(String jeton) reouverture = (_) => const Left(NetworkFailure());

  static Jetons jetons(String appareil) =>
      Jetons(jetonAcces: jeton({'CHAUFFEUR'}), jetonRafraichissement: 'kc', expireDans: 300, jetonAppareil: appareil);

  @override
  Future<Either<Failure, ResultatConnexion>> connecterParTelephone(String t, String a, String l,
      {bool codeOublie = false}) async {
    codesOublies.add(codeOublie);
    return Right(codeOublie ? ValidationAttendue(demandeCode) : SessionOuverte(jetons('j0')));
  }

  @override
  Future<Either<Failure, ResultatConnexion>> suivreDemande(DemandeValidation d) async =>
      Right(acceptee ? SessionOuverte(jetons('j9')) : ValidationAttendue(d));

  @override
  Future<Either<Failure, Jetons>> rouvrirSurAppareil(String jetonAppareil, String appareilId) async {
    presentes.add(jetonAppareil);
    return reouverture(jetonAppareil);
  }

  @override
  Future<Either<Failure, Jetons>> rafraichir(String j) async =>
      refusRafraichissement == null ? Right(jetons('inutile')) : Left(refusRafraichissement!);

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
  late PinStore coffre;
  AuthController auth() => conteneur.read(authControllerProvider.notifier);
  EtatAuth etat() => conteneur.read(authControllerProvider);

  setUp(() async {
    FlutterSecureStorage.setMockInitialValues({});
    depot = FauxDepot();
    coffre = PinStore(InMemoryKeyValueStore());
    conteneur = ProviderContainer(overrides: [
      configProvider.overrideWithValue(const Config(apiUrl: 'http://test', codeAcces: true)),
      authRepositoryProvider.overrideWithValue(depot),
      pinServiceProvider.overrideWithValue(PinService(coffre)),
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

  test('session d\'appareil disponible sans ressaisir le code, seulement session ouverte (ADR 0037)', () async {
    expect(await auth().sessionAppareil(), isNull);
    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    await auth().deverrouiller('27394');

    final appareil = await auth().sessionAppareil();
    expect(appareil!.jeton, 'j1');
    expect(appareil.appareilId, isNotEmpty);
    // Aucun appel au serveur, et la session reste ouverte.
    expect(depot.presentes, ['j0']);
    expect(etat(), isA<Connecte>());

    await auth().verrouiller();
    expect(await auth().sessionAppareil(), isNull);
  });

  test('compte ouvert sur un autre téléphone : retour au numéro, sans passer par le code (ADR 0042)', () async {
    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    await auth().deverrouiller('27394');
    depot.refusRafraichissement = const AuthFailure('Compte ouvert sur un autre téléphone.', 'TELEPHONE_REMPLACE');

    expect(await auth().rafraichir(), isFalse);
    expect((etat() as NonConnecte).message, 'Compte ouvert sur un autre téléphone.');

    // Application relancée : toujours la saisie du numéro, pas le code.
    conteneur.invalidate(authControllerProvider);
    conteneur.read(authControllerProvider);
    await Future<void>.delayed(Duration.zero);
    expect(etat(), isA<NonConnecte>());
  });

  test('numéro changé : session fermée, le message est montré à la connexion', () async {
    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    await auth().deverrouiller('27394');
    await auth().sessionFermee('Votre numéro a été changé.');
    expect((etat() as NonConnecte).message, 'Votre numéro a été changé.');
    expect(await conteneur.read(stockageJetonsProvider).jetonAppareil(), isNull);
  });

  test('code oublié : aucun nouveau code sans l\'accord d\'un administrateur, même en relançant (ADR 0041)', () async {
    await auth().oublierCode();
    expect(etat(), isA<NonConnecte>());
    expect(await auth().codeConfigure(), isFalse);

    // Application relancée : la demande reste due.
    conteneur.invalidate(authControllerProvider);
    conteneur.read(authControllerProvider);
    await Future<void>.delayed(Duration.zero);
    final demande = await auth().connecterParTelephone('0700000000');
    expect(depot.codesOublies, [false, true]);
    expect(demande!.codeOublie, isTrue);
    expect(await auth().suivreDemande(demande), isFalse);
    expect(etat(), isNot(isA<ChoixCode>()));

    depot.acceptee = true;
    expect(await auth().suivreDemande(demande), isTrue);
    expect(etat(), isA<ChoixCode>());
    expect(await auth().configurerCode('38405'), isNull);

    // Accord donné une fois : la connexion suivante redevient ordinaire.
    await auth().deconnecter();
    await auth().connecterParTelephone('0700000000');
    expect(depot.codesOublies.last, isFalse);
  });

  test('code oublié à la reprise, session déjà ouverte : elle est fermée', () async {
    await auth().deconnecter();
    await auth().connecterParTelephone('0700000000');
    expect(etat(), isA<RepriseCode>());
    await auth().oublierCode();
    expect(etat(), isA<NonConnecte>());
    expect(await conteneur.read(stockageJetonsProvider).jetonAcces(), isNull);
    expect(await auth().connecterParTelephone('0700000000'), isNotNull);
  });

  test('cinq codes faux : même validation qu\'un code oublié (ADR 0041)', () async {
    IssueDeverrouillage? issue;
    for (var i = 0; i < PinService.maxAttempts; i++) {
      await coffre.writeLockedUntil(null); // la temporisation entre deux essais n'est pas l'objet du test
      issue = await auth().deverrouiller('11223');
    }
    expect(issue, isA<ReconnexionRequise>());
    expect((etat() as NonConnecte).message, contains('administrateur'));
    expect(await auth().connecterParTelephone('0700000000'), isNotNull);
    expect(depot.codesOublies.last, isTrue);
  });
}
