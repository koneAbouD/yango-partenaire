import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/remboursement_remote_datasource.dart';
import '../../data/repositories_impl/remboursement_repository_impl.dart';
import '../../domain/entities/historique.dart';
import '../../domain/repositories/remboursement_repository.dart';

final remboursementRepositoryProvider = Provider<RemboursementRepository>(
    (ref) => RemboursementRepositoryImpl(RemboursementRemoteDatasource(ref.watch(apiClientProvider))));

final monHistoriqueProvider =
    FutureProvider.autoDispose<Historique>((ref) => ref.watch(remboursementRepositoryProvider).monHistorique().ouEchec());
