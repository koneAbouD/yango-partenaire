import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/demande_numero.dart';
import '../../domain/entities/numero_a_verifier.dart';
import '../../domain/repositories/changement_numero_repository.dart';
import '../datasources/changement_numero_remote_datasource.dart';

class ChangementNumeroRepositoryImpl implements ChangementNumeroRepository {
  const ChangementNumeroRepositoryImpl(this._d);

  final ChangementNumeroRemoteDatasource _d;

  Future<Either<Failure, Unit>> _faire(Future<void> Function() action) => capturer(() async {
        await action();
        return unit;
      });

  @override
  Future<Either<Failure, DemandeNumero?>> maDemande() => capturer(_d.maDemande);

  @override
  Future<Either<Failure, DemandeNumero>> demander(String telephone,
          {required String jetonAppareil, required String appareilId}) =>
      capturer(() => _d.demander(telephone, jetonAppareil, appareilId));

  @override
  Future<Either<Failure, Unit>> annuler() => _faire(_d.annuler);

  @override
  Future<Either<Failure, Unit>> creerPour(String chauffeurId, String telephone) =>
      _faire(() => _d.creerPour(chauffeurId, telephone));

  @override
  Future<Either<Failure, List<NumeroAVerifier>>> aVerifier() => capturer(_d.aVerifier);

  @override
  Future<Either<Failure, Unit>> accepter(String id, VerificationNumero verification) =>
      _faire(() => _d.accepter(id, verification));

  @override
  Future<Either<Failure, Unit>> refuser(String id, String motif) => _faire(() => _d.refuser(id, motif));
}
