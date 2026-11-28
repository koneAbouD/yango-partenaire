import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/fidelite.dart';
import '../entities/niveau.dart';
import '../entities/promotion.dart';

abstract interface class FideliteRepository {
  Future<Either<Failure, Fidelite>> maFidelite();

  Future<Either<Failure, Recompense>> echangerPoints(int lots);

  Future<Either<Failure, List<Promotion>>> promotions();

  Future<Either<Failure, Promotion>> creerPromotion(NouvellePromotion promotion);

  Future<Either<Failure, Promotion>> activerPromotion(String id, bool actif);

  Future<Either<Failure, List<Recompense>>> recompenses(StatutRecompense? statut);

  Future<Either<Failure, Recompense>> deciderRecompense(String id, {required bool accepter, String? motif});

  Future<Either<Failure, List<Niveau>>> niveaux();

  Future<Either<Failure, Niveau>> modifierNiveau(Niveau niveau);
}
