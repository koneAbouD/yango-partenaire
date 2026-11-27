import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/vehicule.dart';

abstract interface class VehiculeRepository {
  /// Véhicule du chauffeur connecté ; `null` s'il n'en a pas.
  Future<Either<Failure, Vehicule?>> monVehicule();

  /// Détache le véhicule actuel chez Yango puis lie celui qui porte cette plaque (ADR 0016).
  Future<Either<Failure, Vehicule>> changer(String immatriculation);
}
