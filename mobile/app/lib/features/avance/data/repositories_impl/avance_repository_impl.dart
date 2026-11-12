import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/avance.dart';
import '../../domain/repositories/avance_repository.dart';
import '../datasources/avance_remote_datasource.dart';

class AvanceRepositoryImpl implements AvanceRepository {
  const AvanceRepositoryImpl(this._datasource);

  final AvanceRemoteDatasource _datasource;

  @override
  Future<Either<Failure, Avance>> demander(int montant, {required String cle}) =>
      capturer(() => _datasource.demander(montant, cle));

  @override
  Future<Either<Failure, Avance>> demanderPour(String chauffeurId, int montant, {required String cle}) =>
      capturer(() => _datasource.demander(montant, cle, chauffeurId: chauffeurId));

  @override
  Future<Either<Failure, Avance>> avance(String id) => capturer(() => _datasource.avance(id));

  @override
  Future<Either<Failure, List<Avance>>> mesAvances() => capturer(_datasource.mesAvances);

  @override
  Future<Either<Failure, List<Avance>>> avances({String? statut, String? chauffeurId}) =>
      capturer(() => _datasource.avances(statut: statut, chauffeurId: chauffeurId));

  @override
  Future<Either<Failure, Avance>> valider(String id) => capturer(() => _datasource.decider(id, valider: true));

  @override
  Future<Either<Failure, Avance>> refuser(String id, String motif) =>
      capturer(() => _datasource.decider(id, valider: false, motif: motif));

  @override
  Future<Either<Failure, Avance>> annuler(String id, String motif) => capturer(() => _datasource.annuler(id, motif));

  @override
  Future<Either<Failure, Avance>> passerEnContentieux(String id, String motif) =>
      capturer(() => _datasource.contentieux(id, motif));
}
