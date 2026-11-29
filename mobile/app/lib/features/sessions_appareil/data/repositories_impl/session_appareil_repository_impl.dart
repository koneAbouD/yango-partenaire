import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/session_appareil.dart';
import '../../domain/repositories/session_appareil_repository.dart';
import '../datasources/session_appareil_remote_datasource.dart';

class SessionAppareilRepositoryImpl implements SessionAppareilRepository {
  const SessionAppareilRepositoryImpl(this._d);

  final SessionAppareilRemoteDatasource _d;

  @override
  Future<Either<Failure, List<SessionAppareil>>> lister(String telephone) => capturer(() => _d.lister(telephone));

  @override
  Future<Either<Failure, Unit>> revoquer(String id) => capturer(() async {
        await _d.revoquer(id);
        return unit;
      });
}
