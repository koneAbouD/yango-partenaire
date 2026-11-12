import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/situation_chauffeur.dart';

abstract class SituationRepository {
  /// Situation du chauffeur connecté.
  Future<Either<Failure, SituationChauffeur>> maSituation();

  Future<Either<Failure, SituationChauffeur>> situation(String chauffeurId);
}
