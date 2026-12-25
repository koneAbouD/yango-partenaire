import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/notification_remote_datasource.dart';
import '../../data/datasources/notifications_vues_local_datasource.dart';
import '../../data/repositories_impl/notification_repository_impl.dart';
import '../../domain/entities/notification.dart';
import '../../domain/repositories/notification_repository.dart';

final notificationRepositoryProvider = Provider<NotificationRepository>(
    (ref) => NotificationRepositoryImpl(NotificationRemoteDatasource(ref.watch(apiClientProvider))));

final mesNotificationsProvider = FutureProvider.autoDispose<List<NotificationPartenaire>>(
    (ref) => ref.watch(notificationRepositoryProvider).mesNotifications().ouEchec());

final alertesProvider = FutureProvider.autoDispose<List<NotificationPartenaire>>(
    (ref) => ref.watch(notificationRepositoryProvider).alertes().ouEchec());

final notificationsVuesProvider = Provider<NotificationsVuesLocalDatasource>((_) => const NotificationsVuesLocalDatasource());

/// Compte dont on retient les notifications vues (un téléphone peut servir à plusieurs chauffeurs).
final compteNotificationsProvider = Provider<String?>((ref) {
  final session = ref.watch(sessionProvider).valueOrNull;
  return session?.telephone ?? session?.nom;
});

/// Dernière notification vue avant l'ouverture de la page ; lue une fois, elle ne bouge plus pendant la visite.
final derniereVueProvider = FutureProvider.autoDispose<DateTime?>((ref) async {
  final compte = ref.watch(compteNotificationsProvider);
  return compte == null ? null : ref.watch(notificationsVuesProvider).lire(compte);
});
