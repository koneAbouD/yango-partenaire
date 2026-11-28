import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/connexion_a_valider.dart';
import '../../domain/repositories/validation_connexion_repository.dart';
import '../datasources/validation_connexion_remote_datasource.dart';

class ValidationConnexionRepositoryImpl implements ValidationConnexionRepository {
  const ValidationConnexionRepositoryImpl(this._d);

  final ValidationConnexionRemoteDatasource _d;

  @override
  Future<Either<Failure, List<ConnexionAValider>>> enAttente() => capturer(_d.enAttente);

  @override
  Future<Either<Failure, Unit>> decider(String id, {required bool accepter}) => capturer(() async {
        await _d.decider(id, accepter: accepter);
        return unit;
      });
}
