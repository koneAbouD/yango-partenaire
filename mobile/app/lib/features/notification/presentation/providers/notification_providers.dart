import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../data/datasources/notification_remote_datasource.dart';
import '../../data/repositories_impl/notification_repository_impl.dart';
import '../../domain/entities/notification.dart';
import '../../domain/repositories/notification_repository.dart';

final notificationRepositoryProvider = Provider<NotificationRepository>(
    (ref) => NotificationRepositoryImpl(NotificationRemoteDatasource(ref.watch(apiClientProvider))));

final mesNotificationsProvider = FutureProvider.autoDispose<List<NotificationPartenaire>>(
    (ref) => ref.watch(notificationRepositoryProvider).mesNotifications().ouEchec());

final alertesProvider = FutureProvider.autoDispose<List<NotificationPartenaire>>(
    (ref) => ref.watch(notificationRepositoryProvider).alertes().ouEchec());
