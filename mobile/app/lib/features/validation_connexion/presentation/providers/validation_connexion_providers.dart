import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/validation_connexion_remote_datasource.dart';
import '../../data/repositories_impl/validation_connexion_repository_impl.dart';
import '../../domain/entities/connexion_a_valider.dart';
import '../../domain/repositories/validation_connexion_repository.dart';

/// `true` : la gestion (back-office) ; `false` : le prospecteur connecté.
final validationConnexionRepositoryProvider = Provider.family<ValidationConnexionRepository, bool>(
    (ref, gestion) => ValidationConnexionRepositoryImpl(ValidationConnexionRemoteDatasource(
        ref.watch(apiClientProvider), gestion ? '/demandes-connexion' : '/prospecteurs/me/demandes-connexion')));

final connexionsAValiderProvider = FutureProvider.autoDispose.family<List<ConnexionAValider>, bool>(
    (ref, gestion) => ref.watch(validationConnexionRepositoryProvider(gestion)).enAttente().ouEchec());
