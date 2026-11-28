import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/notification.dart';
import '../../domain/repositories/notification_repository.dart';
import '../datasources/notification_remote_datasource.dart';

class NotificationRepositoryImpl implements NotificationRepository {
  const NotificationRepositoryImpl(this._datasource);

  final NotificationRemoteDatasource _datasource;

  @override
  Future<Either<Failure, List<NotificationPartenaire>>> mesNotifications() => capturer(_datasource.mesNotifications);

  @override
  Future<Either<Failure, Unit>> enregistrerAppareil(String jetonPush, String plateforme) =>
      capturer(() async {
        await _datasource.enregistrerAppareil(jetonPush, plateforme);
        return unit;
      });

  @override
  Future<Either<Failure, Unit>> supprimerAppareil(String jetonPush) => capturer(() async {
        await _datasource.supprimerAppareil(jetonPush);
        return unit;
      });

  @override
  Future<Either<Failure, List<NotificationPartenaire>>> alertes() => capturer(_datasource.alertes);

  @override
  Future<Either<Failure, Unit>> marquerLue(String id) => capturer(() async {
        await _datasource.marquerLue(id);
        return unit;
      });
}
