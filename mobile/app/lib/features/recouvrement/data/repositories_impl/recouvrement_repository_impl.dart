import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/dette_en_retard.dart';
import '../../domain/entities/tableau_de_bord.dart';
import '../../domain/repositories/recouvrement_repository.dart';
import '../datasources/recouvrement_remote_datasource.dart';

class RecouvrementRepositoryImpl implements RecouvrementRepository {
  const RecouvrementRepositoryImpl(this._datasource);

  final RecouvrementRemoteDatasource _datasource;

  @override
  Future<Either<Failure, List<DetteEnRetard>>> dettesEnRetard() => capturer(_datasource.dettesEnRetard);

  @override
  Future<Either<Failure, TableauDeBord>> tableauDeBord() => capturer(_datasource.tableauDeBord);
}
