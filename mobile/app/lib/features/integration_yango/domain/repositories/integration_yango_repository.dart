import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/etat_integration.dart';

abstract class IntegrationYangoRepository {
  Future<Either<Failure, EtatIntegration>> etat();

  Future<Either<Failure, Unit>> forcerSynchronisation(String flux, {bool complete = false});

  /// Relance d'une opération en échec (nouveau jeton d'idempotence côté serveur).
  Future<Either<Failure, Unit>> relancer(String operationId);
}
