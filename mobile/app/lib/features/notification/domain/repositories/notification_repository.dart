import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/notification.dart';

abstract class NotificationRepository {
  Future<Either<Failure, List<NotificationPartenaire>>> mesNotifications();

  Future<Either<Failure, Unit>> enregistrerAppareil(String jetonPush, String plateforme);

  Future<Either<Failure, List<NotificationPartenaire>>> alertes();

  Future<Either<Failure, Unit>> marquerLue(String id);
}
