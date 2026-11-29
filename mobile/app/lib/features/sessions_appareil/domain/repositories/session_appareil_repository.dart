import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/session_appareil.dart';

/// Téléphones connectés d'un chauffeur ou d'un prospecteur (back-office, ADR 0029).
abstract interface class SessionAppareilRepository {
  Future<Either<Failure, List<SessionAppareil>>> lister(String telephone);

  /// Le téléphone devra refaire une connexion complète.
  Future<Either<Failure, Unit>> revoquer(String id);
}
