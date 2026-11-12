import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/recouvrement_remote_datasource.dart';
import '../../data/repositories_impl/recouvrement_repository_impl.dart';
import '../../domain/entities/dette_en_retard.dart';
import '../../domain/entities/tableau_de_bord.dart';
import '../../domain/repositories/recouvrement_repository.dart';

final recouvrementRepositoryProvider = Provider<RecouvrementRepository>(
    (ref) => RecouvrementRepositoryImpl(RecouvrementRemoteDatasource(ref.watch(apiClientProvider))));

final dettesEnRetardProvider = FutureProvider.autoDispose<List<DetteEnRetard>>(
    (ref) => ref.watch(recouvrementRepositoryProvider).dettesEnRetard().ouEchec());

final tableauDeBordProvider =
    FutureProvider.autoDispose<TableauDeBord>((ref) => ref.watch(recouvrementRepositoryProvider).tableauDeBord().ouEchec());
