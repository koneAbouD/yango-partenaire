import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/jetons.dart';
import '../../domain/entities/resultat_connexion.dart';
import '../../domain/repositories/auth_repository.dart';
import '../datasources/auth_remote_datasource.dart';

class AuthRepositoryImpl implements AuthRepository {
  const AuthRepositoryImpl(this._d);

  final AuthRemoteDatasource _d;

  Future<Either<Failure, Unit>> _sansRetour(Future<void> Function() appel) => capturer(() async {
        await appel();
        return unit;
      });

  @override
  Future<Either<Failure, Jetons>> connecter(String identifiant, String motDePasse) =>
      capturer(() => _d.connecter(identifiant, motDePasse));

  @override
  Future<Either<Failure, ResultatConnexion>> connecterParTelephone(
          String telephone, String appareilId, String appareil,
          {bool codeOublie = false}) =>
      capturer(() => _d.connecterParTelephone(telephone, appareilId, appareil, codeOublie: codeOublie));

  @override
  Future<Either<Failure, ResultatConnexion>> suivreDemande(DemandeValidation demande) =>
      capturer(() => _d.suivreDemande(demande));

  @override
  Future<Either<Failure, Jetons>> rafraichir(String jetonRafraichissement) =>
      capturer(() => _d.rafraichir(jetonRafraichissement));

  @override
  Future<Either<Failure, Jetons>> rouvrirSurAppareil(String jetonAppareil, String appareilId) =>
      capturer(() => _d.rouvrirSurAppareil(jetonAppareil, appareilId));

  @override
  Future<Either<Failure, Unit>> deconnecter(String jetonRafraichissement, {String? jetonAppareil}) =>
      _sansRetour(() => _d.deconnecter(jetonRafraichissement, jetonAppareil: jetonAppareil));

  @override
  Future<Either<Failure, Unit>> motDePasseOublie(String email) => _sansRetour(() => _d.motDePasseOublie(email));
}
