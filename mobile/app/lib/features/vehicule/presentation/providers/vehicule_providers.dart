import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/vehicule_remote_datasource.dart';
import '../../data/repositories_impl/vehicule_repository_impl.dart';
import '../../domain/entities/vehicule.dart';
import '../../domain/repositories/vehicule_repository.dart';

final vehiculeRepositoryProvider = Provider<VehiculeRepository>(
  (ref) => VehiculeRepositoryImpl(VehiculeRemoteDatasource(ref.watch(apiClientProvider))),
);

final monVehiculeProvider = FutureProvider.autoDispose<Vehicule?>(
  (ref) => ref.watch(vehiculeRepositoryProvider).monVehicule().ouEchec(),
);
