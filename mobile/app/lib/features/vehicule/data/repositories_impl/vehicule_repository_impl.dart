import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/vehicule.dart';
import '../../domain/repositories/vehicule_repository.dart';
import '../datasources/vehicule_remote_datasource.dart';

class VehiculeRepositoryImpl implements VehiculeRepository {
  const VehiculeRepositoryImpl(this._datasource);

  final VehiculeRemoteDatasource _datasource;

  @override
  Future<Either<Failure, Vehicule?>> monVehicule() => capturer(_datasource.monVehicule);

  @override
  Future<Either<Failure, Vehicule>> changer(String immatriculation) =>
      capturer(() => _datasource.changer(immatriculation));
}
