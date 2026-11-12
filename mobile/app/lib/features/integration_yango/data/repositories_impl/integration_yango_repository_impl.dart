import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/etat_integration.dart';
import '../../domain/repositories/integration_yango_repository.dart';
import '../datasources/integration_yango_remote_datasource.dart';

class IntegrationYangoRepositoryImpl implements IntegrationYangoRepository {
  const IntegrationYangoRepositoryImpl(this._datasource);

  final IntegrationYangoRemoteDatasource _datasource;

  @override
  Future<Either<Failure, EtatIntegration>> etat() => capturer(_datasource.etat);

  @override
  Future<Either<Failure, Unit>> forcerSynchronisation(String flux, {bool complete = false}) => capturer(() async {
        await _datasource.forcer(flux, complete);
        return unit;
      });

  @override
  Future<Either<Failure, Unit>> relancer(String operationId) => capturer(() async {
        await _datasource.relancer(operationId);
        return unit;
      });
}
