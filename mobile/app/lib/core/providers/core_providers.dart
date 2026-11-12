import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../features/auth/domain/entities/session.dart';
import '../../features/auth/domain/repositories/auth_repository.dart';
import '../config/app_config.dart';
import '../network/api_client.dart';

/// Surchargés au démarrage (`ProviderScope.overrides`) et dans les tests.
final configProvider = Provider<Config>((ref) => throw UnimplementedError('configProvider'));
final authRepositoryProvider = Provider<AuthRepository>((ref) => throw UnimplementedError('authRepositoryProvider'));

final sessionProvider = StreamProvider<Session?>((ref) async* {
  final auth = ref.watch(authRepositoryProvider);
  yield auth.courante;
  yield* auth.sessions;
});

final dioProvider = Provider<Dio>((ref) {
  final config = ref.watch(configProvider);
  final auth = ref.watch(authRepositoryProvider);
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
  return dio;
});

final apiClientProvider = Provider<ApiClient>((ref) => ApiClient(ref.watch(dioProvider)));
