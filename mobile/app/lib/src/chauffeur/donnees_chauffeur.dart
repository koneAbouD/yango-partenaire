import 'package:api_client/api_client.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../providers.dart';

final maSituationProvider = FutureProvider.autoDispose<SituationChauffeur>((ref) => ref.watch(apiProvider).maSituation());

final monHistoriqueProvider = FutureProvider.autoDispose<Historique>((ref) => ref.watch(apiProvider).monHistorique());

final mesNotificationsProvider =
    FutureProvider.autoDispose<List<Notification>>((ref) => ref.watch(apiProvider).mesNotifications());

/// Suivi d'une avance jusqu'à la fin de la recharge (rafraîchi toutes les 3 s tant qu'elle est en cours).
final suiviAvanceProvider = StreamProvider.autoDispose.family<Avance, String>((ref, id) async* {
  final api = ref.watch(apiProvider);
  while (true) {
    final avance = await api.avance(id);
    yield avance;
    if (!{StatutAvance.validee, StatutAvance.rechargeEnCours}.contains(avance.statut)) {
      return;
    }
    await Future<void>.delayed(const Duration(seconds: 3));
  }
});
