import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/connexion_a_valider.dart';

/// Connexions à valider : celles du prospecteur connecté, ou toutes celles de la gestion (back-office).
abstract interface class ValidationConnexionRepository {
  Future<Either<Failure, List<ConnexionAValider>>> enAttente();

  Future<Either<Failure, Unit>> decider(String id, {required bool accepter});
}
