import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/historique.dart';
import '../../domain/entities/remboursement.dart';
import '../../domain/repositories/remboursement_repository.dart';
import '../datasources/remboursement_remote_datasource.dart';

class RemboursementRepositoryImpl implements RemboursementRepository {
  const RemboursementRepositoryImpl(this._datasource);

  final RemboursementRemoteDatasource _datasource;

  @override
  Future<Either<Failure, Historique>> monHistorique() => capturer(() => _datasource.historique('moi'));

  @override
  Future<Either<Failure, Historique>> historique(String chauffeurId) =>
      capturer(() => _datasource.historique(chauffeurId));

  @override
  Future<Either<Failure, Remboursement>> encaisserEspeces(String chauffeurId, int montant,
          {String? reference, required String cle}) =>
      capturer(() => _datasource.encaisserEspeces(chauffeurId, montant, reference, cle));
}
