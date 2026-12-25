import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_push/tmk_push.dart';

import '../../../../core/providers/core_providers.dart';
import '../../data/push/api_push_registrar.dart';
import 'notification_providers.dart';

/// Notifications push du téléphone (paquet `tmk_push`, repris de VTC Manager), remplaçables en test.
abstract class NotificationsPush {
  /// Rattache le téléphone au chauffeur connecté (permission demandée la première fois).
  Future<void> attacher(PushRegistrar registrar);

  /// Retire le téléphone du compte, **avant** la révocation de la session.
  Future<void> detacher();

  void marquerPrete();

  void marquerVerrouillee();

  /// Notifications touchées, à ouvrir une fois l'application déverrouillée.
  Stream<PushMessage> get liens;

  /// Notifications reçues application ouverte : le système n'affiche alors rien sur Android.
  Stream<PushMessage> get recues;
}

class NotificationsPushFirebase implements NotificationsPush {
  const NotificationsPushFirebase();

  PushService get _service => PushService.instance;

  @override
  Future<void> attacher(PushRegistrar registrar) async {
    await _service.demanderPermission();
    await _service.attacherSession(registrar);
  }

  @override
  Future<void> detacher() => _service.detacherSession();

  @override
  void marquerPrete() => _service.marquerPrete();

  @override
  void marquerVerrouillee() => _service.marquerVerrouillee();

  @override
  Stream<PushMessage> get liens => _service.liens;

  @override
  Stream<PushMessage> get recues => _service.messagesAuPremierPlan;
}

/// Back-office web et tests : aucune notification push.
class NotificationsPushInactives implements NotificationsPush {
  const NotificationsPushInactives();

  @override
  Future<void> attacher(PushRegistrar registrar) async {}

  @override
  Future<void> detacher() async {}

  @override
  void marquerPrete() {}

  @override
  void marquerVerrouillee() {}

  @override
  Stream<PushMessage> get liens => const Stream.empty();

  @override
  Stream<PushMessage> get recues => const Stream.empty();
}

/// Actives sur l'application mobile seulement (celle qui a un code d'accès).
final notificationsPushProvider = Provider<NotificationsPush>(
  (ref) => ref.watch(configProvider).codeAcces ? const NotificationsPushFirebase() : const NotificationsPushInactives(),
);

final pushRegistrarProvider = Provider<PushRegistrar>(
  (ref) => ApiPushRegistrar(ref.watch(notificationRepositoryProvider)),
);
