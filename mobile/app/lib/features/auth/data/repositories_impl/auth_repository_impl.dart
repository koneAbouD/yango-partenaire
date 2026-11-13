import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/jetons.dart';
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
  Future<Either<Failure, Unit>> demanderCode(String telephone) => _sansRetour(() => _d.demanderCode(telephone));

  @override
  Future<Either<Failure, Jetons>> verifierCode(String telephone, String code) =>
      capturer(() => _d.verifierCode(telephone, code));

  @override
  Future<Either<Failure, Jetons>> rafraichir(String jetonRafraichissement) =>
      capturer(() => _d.rafraichir(jetonRafraichissement));

  @override
  Future<Either<Failure, Unit>> deconnecter(String jetonRafraichissement) =>
      _sansRetour(() => _d.deconnecter(jetonRafraichissement));

  @override
  Future<Either<Failure, Unit>> definirMotDePasse(String motDePasse) =>
      _sansRetour(() => _d.definirMotDePasse(motDePasse));

  @override
  Future<Either<Failure, Unit>> motDePasseOublie(String email) => _sansRetour(() => _d.motDePasseOublie(email));
}
