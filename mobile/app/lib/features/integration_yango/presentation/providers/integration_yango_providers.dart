import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/integration_yango_remote_datasource.dart';
import '../../data/repositories_impl/integration_yango_repository_impl.dart';
import '../../domain/entities/etat_integration.dart';
import '../../domain/repositories/integration_yango_repository.dart';

final integrationYangoRepositoryProvider = Provider<IntegrationYangoRepository>(
    (ref) => IntegrationYangoRepositoryImpl(IntegrationYangoRemoteDatasource(ref.watch(apiClientProvider))));

final etatIntegrationProvider =
    FutureProvider.autoDispose<EtatIntegration>((ref) => ref.watch(integrationYangoRepositoryProvider).etat().ouEchec());
