import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/fidelite_remote_datasource.dart';
import '../../data/repositories_impl/fidelite_repository_impl.dart';
import '../../domain/entities/fidelite.dart';
import '../../domain/entities/niveau.dart';
import '../../domain/entities/promotion.dart';
import '../../domain/repositories/fidelite_repository.dart';

final fideliteRepositoryProvider = Provider<FideliteRepository>(
    (ref) => FideliteRepositoryImpl(FideliteRemoteDatasource(ref.watch(apiClientProvider))));

final maFideliteProvider =
    FutureProvider.autoDispose<Fidelite>((ref) => ref.watch(fideliteRepositoryProvider).maFidelite().ouEchec());

final promotionsProvider =
    FutureProvider.autoDispose<List<Promotion>>((ref) => ref.watch(fideliteRepositoryProvider).promotions().ouEchec());

final recompensesProvider = FutureProvider.autoDispose.family<List<Recompense>, StatutRecompense?>(
    (ref, statut) => ref.watch(fideliteRepositoryProvider).recompenses(statut).ouEchec());

final niveauxProvider =
    FutureProvider.autoDispose<List<Niveau>>((ref) => ref.watch(fideliteRepositoryProvider).niveaux().ouEchec());
