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
  final numeros = <String>[];
  Failure? panne;
  bool acceptee = false;
  Failure? refusRafraichissement;
  static final demandeCode = DemandeValidation(
      demandeId: 'd1', jetonSuivi: 's', parGestion: true, codeOublie: true, expireLe: DateTime(2100));
  Either<Failure, Jetons> Function(String jeton) reouverture = (_) => const Left(NetworkFailure());

  static Jetons jetons(String appareil) =>
      Jetons(jetonAcces: jeton({'CHAUFFEUR'}, identifiant: '2250700000000'), jetonRafraichissement: 'kc', expireDans: 300, jetonAppareil: appareil);

  @override
  Future<Either<Failure, ResultatConnexion>> connecterParTelephone(String t, String a, String l,
      {bool codeOublie = false}) async {
    if (panne != null) return Left(panne!);
    codesOublies.add(codeOublie);
    numeros.add(t);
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

  Future<void> relancer() async {
    conteneur.invalidate(authControllerProvider);
    conteneur.read(authControllerProvider);
    await Future<void>.delayed(Duration.zero);
  }

  DemandeValidation? demandeEnCours() => (etat() as NouveauCodeDemande).demande;

  test('code oublié : demande envoyée sans ressaisir le numéro, reprise si l\'application est relancée (ADR 0041)',
      () async {
    expect(await auth().oublierCode(), isNull);
    expect(depot.numeros.last, '0700000000');
    expect(depot.codesOublies, [false, true]);
    expect(await auth().codeConfigure(), isFalse);
    expect(demandeEnCours()!.demandeId, 'd1');

    await relancer();
    final demande = demandeEnCours()!;
    expect((demande.demandeId, demande.jetonSuivi, demande.codeOublie), ('d1', 's', true));
    expect(depot.codesOublies, hasLength(2), reason: 'la même demande est suivie, aucune autre n\'est créée');
    expect(await auth().suivreDemande(demande), isFalse);
    expect(etat(), isA<NouveauCodeDemande>());

    depot.acceptee = true;
    expect(await auth().suivreDemande(demande), isTrue);
    expect(etat(), isA<ChoixCode>());
    expect(await auth().configurerCode('38405'), isNull);

    // Accord donné une fois : la connexion suivante redevient ordinaire.
    await auth().deconnecter();
    await auth().connecterParTelephone('0700000000');
    expect(depot.codesOublies.last, isFalse);
  });

  test('code oublié sans réseau : rien n\'est perdu, le code resservira', () async {
    depot.panne = const NetworkFailure();
    expect(await auth().oublierCode(), isNotNull);
    expect(etat(), isA<Verrouille>());
    expect(await auth().codeConfigure(), isTrue);

    // Code retrouvé : plus aucune validation n'est due.
    depot.panne = null;
    depot.reouverture = (_) => Right(FauxDepot.jetons('j1'));
    expect(await auth().deverrouiller('27394'), isA<Deverrouille>());
    await auth().deconnecter();
    await auth().connecterParTelephone('0700000000');
    expect(depot.codesOublies.last, isFalse);
  });

  test('numéro que le serveur ne reconnaît plus : il est à ressaisir, l\'accord reste dû', () async {
    depot.panne = const AuthFailure('Aucun compte actif.');
    expect(await auth().oublierCode(), isNull);
    expect((etat() as NonConnecte).message, 'Aucun compte actif.');
    depot.panne = null;
    expect(await auth().connecterParTelephone('0711111111'), isNull);
    expect(depot.codesOublies.last, isTrue);
    expect(etat(), isA<NouveauCodeDemande>());
  });

  test('autre numéro : la demande est abandonnée, l\'accord d\'un administrateur reste dû', () async {
    await auth().oublierCode();
    await auth().abandonnerDemandeCode();
    expect(etat(), isA<NonConnecte>());
    await relancer();
    expect(etat(), isA<NonConnecte>());
    await auth().connecterParTelephone('0700000000');
    expect(depot.codesOublies.last, isTrue);
    expect(etat(), isA<NouveauCodeDemande>());
  });

  test('code oublié à la reprise, session déjà ouverte : elle est fermée', () async {
    await auth().deconnecter();
    await auth().connecterParTelephone('0700000000');
    expect(etat(), isA<RepriseCode>());
    expect(await auth().oublierCode(), isNull);
    expect(etat(), isA<NouveauCodeDemande>());
    expect(await conteneur.read(stockageJetonsProvider).jetonAcces(), isNull);
  });

  Future<IssueDeverrouillage?> cinqCodesFaux() async {
    IssueDeverrouillage? issue;
    for (var i = 0; i < PinService.maxAttempts; i++) {
      await coffre.writeLockedUntil(null); // la temporisation entre deux essais n'est pas l'objet du test
      issue = await auth().deverrouiller('11223');
    }
    return issue;
  }

  test('cinq codes faux : la demande part d\'elle-même (ADR 0041)', () async {
    expect(await cinqCodesFaux(), isA<ReconnexionRequise>());
    expect((etat() as NouveauCodeDemande).bloque, isTrue);
    expect(demandeEnCours(), isNotNull);
    expect(depot.numeros.last, '0700000000');
    expect(depot.codesOublies.last, isTrue);
  });

  test('cinq codes faux sans réseau : la demande se renvoie, même après une relance', () async {
    depot.panne = const NetworkFailure();
    await cinqCodesFaux();
    expect(demandeEnCours(), isNull);
    await relancer();
    expect(demandeEnCours(), isNull);
    expect(await auth().renvoyerDemandeCode(), isNotNull);

    depot.panne = null;
    expect(await auth().renvoyerDemandeCode(), isNull);
    expect(demandeEnCours()!.demandeId, 'd1');
  });
}
