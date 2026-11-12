import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/situation_chauffeur.dart';
import '../../domain/repositories/situation_repository.dart';
import '../datasources/situation_remote_datasource.dart';

class SituationRepositoryImpl implements SituationRepository {
  const SituationRepositoryImpl(this._datasource);

  final SituationRemoteDatasource _datasource;

  @override
  Future<Either<Failure, SituationChauffeur>> maSituation() => capturer(() => _datasource.situation('moi'));

  @override
  Future<Either<Failure, SituationChauffeur>> situation(String chauffeurId) =>
      capturer(() => _datasource.situation(chauffeurId));
}
