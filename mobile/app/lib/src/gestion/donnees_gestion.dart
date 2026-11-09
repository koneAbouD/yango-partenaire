import 'package:api_client/api_client.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../providers.dart';

final avancesParStatutProvider =
    FutureProvider.autoDispose.family<List<Avance>, String>((ref, statut) => ref.watch(apiProvider).avances(statut: statut));

final dettesEnRetardProvider =
    FutureProvider.autoDispose<List<DetteEnRetard>>((ref) => ref.watch(apiProvider).dettesEnRetard());

final tableauDeBordProvider = FutureProvider.autoDispose<TableauDeBord>((ref) => ref.watch(apiProvider).tableauDeBord());

final alertesProvider = FutureProvider.autoDispose<List<Notification>>((ref) => ref.watch(apiProvider).alertes());

final integrationProvider = FutureProvider.autoDispose<EtatIntegration>((ref) => ref.watch(apiProvider).etatIntegration());

final rechercheChauffeursProvider = FutureProvider.autoDispose
    .family<List<FicheChauffeur>, String>((ref, texte) => ref.watch(apiProvider).chauffeurs(recherche: texte));

final ficheChauffeurProvider = FutureProvider.autoDispose.family<(FicheChauffeur, SituationChauffeur, Historique), String>(
  (ref, id) async {
    final api = ref.watch(apiProvider);
    final resultats = await Future.wait([api.chauffeur(id), api.situation(id), api.historique(id)]);
    return (resultats[0] as FicheChauffeur, resultats[1] as SituationChauffeur, resultats[2] as Historique);
  },
);
