import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../remboursement/domain/entities/historique.dart';
import '../../../remboursement/presentation/providers/remboursement_providers.dart';
import '../../../situation/domain/entities/situation_chauffeur.dart';
import '../../../situation/presentation/providers/situation_providers.dart';
import '../../../vehicule/domain/entities/vehicule.dart';
import '../../data/datasources/chauffeur_remote_datasource.dart';
import '../../data/repositories_impl/chauffeur_repository_impl.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/repositories/chauffeur_repository.dart';

final chauffeurRepositoryProvider = Provider<ChauffeurRepository>(
    (ref) => ChauffeurRepositoryImpl(ChauffeurRemoteDatasource(ref.watch(apiClientProvider))));

final rechercheChauffeursProvider = FutureProvider.autoDispose
    .family<List<FicheChauffeur>, String>((ref, texte) => ref.watch(chauffeurRepositoryProvider).rechercher(texte).ouEchec());

/// Nombre de chauffeurs chargés d'un coup par la liste du back-office (plafond du serveur) ; recherche, filtres et
/// tris se font ensuite sur place, sans aller-retour.
const limiteListeChauffeurs = 500;

/// Tout le parc, pour la liste du back-office.
final chauffeursParcProvider = FutureProvider.autoDispose<List<FicheChauffeur>>(
    (ref) => ref.watch(chauffeurRepositoryProvider).rechercher('', limite: limiteListeChauffeurs).ouEchec());

/// Fiche complète vue du back-office : identité, situation de crédit, historique.
/// Véhicules du parc (copie synchronisée), filtrés par plaque, marque ou modèle.
final vehiculesParcProvider = FutureProvider.autoDispose
    .family<List<VehiculeParc>, String>((ref, texte) => ref.watch(chauffeurRepositoryProvider).vehicules(texte).ouEchec());

/// Plafond du serveur pour la liste des véhicules du back-office, chargée d'un coup.
const limiteListeVehicules = 500;

/// Tout le parc de véhicules, pour la liste du back-office (recherche, filtres et tris sur place).
final vehiculesListeProvider = FutureProvider.autoDispose<List<VehiculeParc>>(
    (ref) => ref.watch(chauffeurRepositoryProvider).vehicules('', limite: limiteListeVehicules).ouEchec());

final ficheChauffeurProvider =
    FutureProvider.autoDispose.family<(FicheChauffeur, SituationChauffeur, Historique), String>((ref, id) async {
  final (fiche, situation, historique) = await (
    ref.watch(chauffeurRepositoryProvider).fiche(id).ouEchec(),
    ref.watch(situationRepositoryProvider).situation(id).ouEchec(),
    ref.watch(remboursementRepositoryProvider).historique(id).ouEchec(),
  ).wait;
  return (fiche, situation, historique);
});

/// Véhicule lié au chauffeur (fiche du back-office), `null` s'il n'en a pas.
final vehiculeChauffeurProvider = FutureProvider.autoDispose.family<Vehicule?, String>(
    (ref, id) => ref.watch(chauffeurRepositoryProvider).vehiculeDe(id).ouEchec());

/// Fiche d'un véhicule du parc, lue chez Yango (ADR 0031).
final ficheVehiculeProvider = FutureProvider.autoDispose
    .family<FicheVehicule, String>((ref, id) => ref.watch(chauffeurRepositoryProvider).ficheVehicule(id).ouEchec());
