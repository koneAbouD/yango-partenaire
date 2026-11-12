import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/repositories/brouillon_repository.dart';
import '../datasources/brouillon_local_datasource.dart';

class BrouillonRepositoryImpl implements BrouillonRepository {
  const BrouillonRepositoryImpl(this._local);

  final BrouillonLocalDatasource _local;

  @override
  Future<Either<Failure, List<Brouillon>>> tous() => capturer(_local.tous);

  @override
  Future<Either<Failure, Unit>> enregistrer(Brouillon brouillon) => capturer(() async {
        await _local.enregistrer(brouillon);
        return unit;
      });

  @override
  Future<Either<Failure, Unit>> supprimer(String id) => capturer(() async {
        await _local.supprimer(id);
        return unit;
      });

  @override
  Future<Either<Failure, List<int>>> lirePhoto(String chemin) => capturer(() => _local.lirePhoto(chemin));

  @override
  Future<Either<Failure, String>> conserverPhoto(String brouillonId, String typeDocument, List<int> octets) =>
      capturer(() => _local.conserverPhoto(brouillonId, typeDocument, octets));

  @override
  Future<String> identifiantAppareil() => _local.identifiantAppareil();
}
