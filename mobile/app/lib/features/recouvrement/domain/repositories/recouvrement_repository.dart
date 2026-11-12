import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/dette_en_retard.dart';
import '../entities/tableau_de_bord.dart';

abstract class RecouvrementRepository {
  Future<Either<Failure, List<DetteEnRetard>>> dettesEnRetard();

  Future<Either<Failure, TableauDeBord>> tableauDeBord();
}
