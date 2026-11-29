import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/session_appareil_remote_datasource.dart';
import '../../data/repositories_impl/session_appareil_repository_impl.dart';
import '../../domain/entities/session_appareil.dart';
import '../../domain/repositories/session_appareil_repository.dart';

final sessionAppareilRepositoryProvider = Provider<SessionAppareilRepository>(
    (ref) => SessionAppareilRepositoryImpl(SessionAppareilRemoteDatasource(ref.watch(apiClientProvider))));

/// Sessions des téléphones d'un numéro, les plus récentes d'abord.
final sessionsAppareilProvider = FutureProvider.autoDispose.family<List<SessionAppareil>, String>(
    (ref, telephone) => ref.watch(sessionAppareilRepositoryProvider).lister(telephone).ouEchec());
