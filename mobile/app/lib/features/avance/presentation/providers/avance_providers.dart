import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/avance_remote_datasource.dart';
import '../../data/repositories_impl/avance_repository_impl.dart';
import '../../domain/entities/avance.dart';
import '../../domain/repositories/avance_repository.dart';

// ── Datasource → Repository ───────────────────────────────────────────────────

final _avanceDatasourceProvider =
    Provider<AvanceRemoteDatasource>((ref) => AvanceRemoteDatasource(ref.watch(apiClientProvider)));

final avanceRepositoryProvider =
    Provider<AvanceRepository>((ref) => AvanceRepositoryImpl(ref.watch(_avanceDatasourceProvider)));

// ── Lectures ──────────────────────────────────────────────────────────────────

/// File de validation, recharges en cours, échecs (back-office).
final avancesParStatutProvider = FutureProvider.autoDispose
    .family<List<Avance>, String>((ref, statut) => ref.watch(avanceRepositoryProvider).avances(statut: statut).ouEchec());

/// Suivi d'une avance jusqu'à la fin de la recharge (rafraîchi toutes les 3 s tant qu'elle est en cours).
final suiviAvanceProvider = StreamProvider.autoDispose.family<Avance, String>((ref, id) async* {
  final repository = ref.watch(avanceRepositoryProvider);
  while (true) {
    final avance = await repository.avance(id).ouEchec();
    yield avance;
    if (!avance.statut.rechargeEnAttente) {
      return;
    }
    await Future<void>.delayed(const Duration(seconds: 3));
  }
});
