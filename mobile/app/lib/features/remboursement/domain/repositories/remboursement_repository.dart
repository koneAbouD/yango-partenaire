import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/historique.dart';
import '../entities/remboursement.dart';

abstract class RemboursementRepository {
  Future<Either<Failure, Historique>> monHistorique();

  Future<Either<Failure, Historique>> historique(String chauffeurId);

  /// Encaissement en espèces par un gestionnaire, imputé en FIFO sur les échéances.
  Future<Either<Failure, Remboursement>> encaisserEspeces(String chauffeurId, int montant,
      {String? reference, required String cle});
}
