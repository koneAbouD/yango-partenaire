import 'package:api_client/api_client.dart';
import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'auth/authentification.dart';
import 'auth/session.dart';
import 'config.dart';

/// Surchargés au démarrage (`ProviderScope.overrides`) et dans les tests.
final configProvider = Provider<Config>((ref) => throw UnimplementedError('configProvider'));
final authProvider = Provider<Authentification>((ref) => throw UnimplementedError('authProvider'));

final sessionProvider = StreamProvider<Session?>((ref) async* {
  final auth = ref.watch(authProvider);
  yield auth.courante;
  yield* auth.sessions;
});

final apiProvider = Provider<PartenaireApi>((ref) {
  final config = ref.watch(configProvider);
  final auth = ref.watch(authProvider);
  final dio = Dio(BaseOptions(
    baseUrl: config.apiUrl,
    connectTimeout: const Duration(seconds: 10),
    receiveTimeout: const Duration(seconds: 30),
  ));
  dio.interceptors.add(InterceptorsWrapper(onRequest: (options, handler) {
    final jeton = auth.courante?.jetonAcces;
    if (jeton != null) {
      options.headers['Authorization'] = 'Bearer $jeton';
    }
    handler.next(options);
  }));
  return PartenaireApi(dio);
});
