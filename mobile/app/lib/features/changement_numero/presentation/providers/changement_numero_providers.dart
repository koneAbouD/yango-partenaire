import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/changement_numero_remote_datasource.dart';
import '../../data/datasources/refus_vus_local_datasource.dart';
import '../../data/repositories_impl/changement_numero_repository_impl.dart';
import '../../domain/entities/demande_numero.dart';
import '../../domain/entities/numero_a_verifier.dart';
import '../../domain/repositories/changement_numero_repository.dart';

final changementNumeroRepositoryProvider = Provider<ChangementNumeroRepository>(
    (ref) => ChangementNumeroRepositoryImpl(ChangementNumeroRemoteDatasource(ref.watch(apiClientProvider))));

/// Dernière demande du chauffeur connecté.
final maDemandeNumeroProvider = FutureProvider.autoDispose<DemandeNumero?>(
    (ref) => ref.watch(changementNumeroRepositoryProvider).maDemande().ouEchec());

final refusVusProvider = Provider<RefusVusLocalDatasource>((_) => RefusVusLocalDatasource());

/// Gestion : changements de numéro à vérifier par téléphone.
final numerosAVerifierProvider = FutureProvider.autoDispose<List<NumeroAVerifier>>(
    (ref) => ref.watch(changementNumeroRepositoryProvider).aVerifier().ouEchec());
