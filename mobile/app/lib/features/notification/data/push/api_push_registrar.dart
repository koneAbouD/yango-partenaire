import 'package:tmk_push/tmk_push.dart';

import '../../../../core/error/failure.dart';
import '../../domain/repositories/notification_repository.dart';

/// Jeton push du téléphone déposé et retiré auprès du backend (`/notifications/appareils`, chauffeurs).
class ApiPushRegistrar implements PushRegistrar {
  const ApiPushRegistrar(this._notifications);

  final NotificationRepository _notifications;

  @override
  Future<void> enregistrer({required String token, required String plateforme}) =>
      _notifications.enregistrerAppareil(token, plateforme).ouEchec();

  @override
  Future<void> revoquer(String token) => _notifications.supprimerAppareil(token).ouEchec();
}
