import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/fidelite.dart';
import '../../domain/entities/niveau.dart';
import '../../domain/entities/promotion.dart';
import '../../domain/repositories/fidelite_repository.dart';
import '../datasources/fidelite_remote_datasource.dart';

class FideliteRepositoryImpl implements FideliteRepository {
  const FideliteRepositoryImpl(this._d);

  final FideliteRemoteDatasource _d;

  @override
  Future<Either<Failure, Fidelite>> maFidelite() => capturer(_d.maFidelite);

  @override
  Future<Either<Failure, Recompense>> echangerPoints(int lots) => capturer(() => _d.echangerPoints(lots));

  @override
  Future<Either<Failure, List<Promotion>>> promotions() => capturer(_d.promotions);

  @override
  Future<Either<Failure, Promotion>> creerPromotion(NouvellePromotion promotion) =>
      capturer(() => _d.creerPromotion(promotion));

  @override
  Future<Either<Failure, Promotion>> activerPromotion(String id, bool actif) =>
      capturer(() => _d.activerPromotion(id, actif));

  @override
  Future<Either<Failure, List<Recompense>>> recompenses(StatutRecompense? statut) =>
      capturer(() => _d.recompenses(statut?.code));

  @override
  Future<Either<Failure, Recompense>> deciderRecompense(String id, {required bool accepter, String? motif}) =>
      capturer(() => _d.deciderRecompense(id, accepter, motif));

  @override
  Future<Either<Failure, List<Niveau>>> niveaux() => capturer(_d.niveaux);

  @override
  Future<Either<Failure, Niveau>> modifierNiveau(Niveau niveau) => capturer(() => _d.modifierNiveau(niveau));
}
