import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/situation_remote_datasource.dart';
import '../../data/repositories_impl/situation_repository_impl.dart';
import '../../domain/entities/situation_chauffeur.dart';
import '../../domain/repositories/situation_repository.dart';

final situationRepositoryProvider = Provider<SituationRepository>(
    (ref) => SituationRepositoryImpl(SituationRemoteDatasource(ref.watch(apiClientProvider))));

final maSituationProvider = FutureProvider.autoDispose<SituationChauffeur>(
    (ref) => ref.watch(situationRepositoryProvider).maSituation().ouEchec());
