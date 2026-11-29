import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../auth/presentation/providers/auth_controller.dart';
import '../../data/datasources/brouillon_local_datasource.dart';
import '../../data/datasources/prospection_remote_datasource.dart';
import '../../data/repositories_impl/brouillon_repository_impl.dart';
import '../../data/repositories_impl/capture_repository_impl.dart';
import '../../data/repositories_impl/prospection_repository_impl.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/etape_inscription.dart';
import '../../domain/entities/gains.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/repositories/brouillon_repository.dart';
import '../../domain/repositories/capture_repository.dart';
import '../../domain/repositories/prospection_repository.dart';
import '../../domain/usecases/envoyer_brouillons_usecase.dart';
import '../../domain/entities/profil_chauffeur.dart';

// ── Datasources → Repositories ────────────────────────────────────────────────

final prospectionRepositoryProvider = Provider<ProspectionRepository>(
    (ref) => ProspectionRepositoryImpl(ProspectionRemoteDatasource(ref.watch(apiClientProvider))));

/// Surchargé dans les tests (pas de stockage sécurisé ni de système de fichiers).
final brouillonRepositoryProvider =
    Provider<BrouillonRepository>((ref) => BrouillonRepositoryImpl(BrouillonLocalDatasource()));

final envoyerBrouillonsProvider = Provider<EnvoyerBrouillonsUseCase>((ref) =>
    EnvoyerBrouillonsUseCase(ref.watch(prospectionRepositoryProvider), ref.watch(brouillonRepositoryProvider)));

// ── Lectures ──────────────────────────────────────────────────────────────────

final mesGainsProvider =
    FutureProvider.autoDispose<Gains>((ref) => ref.watch(prospectionRepositoryProvider).mesGains().ouEchec());

final brouillonsProvider =
    FutureProvider.autoDispose<List<Brouillon>>((ref) => ref.watch(brouillonRepositoryProvider).tous().ouEchec());

/// Dossiers de chauffeurs à une étape (filtre commun avec les véhicules).
final inscriptionsParEtapeProvider = FutureProvider.autoDispose.family<List<Inscription>, EtapeInscription>(
    (ref, etape) => ref.watch(prospectionRepositoryProvider).inscriptions(statuts: etape.statutsChauffeur).ouEchec());

/// Demandes de véhicules à une étape.
final demandesVehiculeParEtapeProvider = FutureProvider.autoDispose.family<List<DemandeVehicule>, EtapeInscription>(
    (ref, etape) =>
        ref.watch(prospectionRepositoryProvider).demandesVehicule(statuts: etape.statutsVehicule).ouEchec());

final inscriptionProvider = FutureProvider.autoDispose
    .family<Inscription, String>((ref, id) => ref.watch(prospectionRepositoryProvider).inscription(id).ouEchec());

final photoProvider = FutureProvider.autoDispose.family<List<int>, (String, String)>(
    (ref, cle) => ref.watch(prospectionRepositoryProvider).photo(cle.$1, cle.$2).ouEchec());

final prospecteursProvider =
    FutureProvider.autoDispose<List<Prospecteur>>((ref) => ref.watch(prospectionRepositoryProvider).prospecteurs().ouEchec());

final relevesDuMoisProvider = FutureProvider.autoDispose
    .family<List<Releve>, String>((ref, mois) => ref.watch(prospectionRepositoryProvider).releves(mois).ouEchec());

/// Surchargé dans les tests (pas d'appareil photo).
final captureRepositoryProvider = Provider<CaptureRepository>((ref) =>
    CaptureRepositoryImpl(sortieAttendue: ref.watch(gestionnaireSessionProvider).sortieAttendue));

/// Profil d'un chauffeur inscrit par le prospecteur connecté (ADR 0024).
final profilChauffeurProvider = FutureProvider.autoDispose
    .family<ProfilChauffeur, String>((ref, id) => ref.watch(prospectionRepositoryProvider).profilChauffeur(id).ouEchec());

/// Nouveaux véhicules demandés par les prospecteurs, en attente de la gestion (ADR 0025).
final demandesVehiculeProvider = FutureProvider.autoDispose<List<DemandeVehicule>>(
    (ref) => ref.watch(prospectionRepositoryProvider).demandesVehicule().ouEchec());
