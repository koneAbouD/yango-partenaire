import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../error/failure.dart';
import '../../features/auth/domain/entities/session.dart';
import '../../features/auth/presentation/providers/auth_controller.dart';
import '../../features/auth/presentation/providers/etat_auth.dart';
import '../config/app_config.dart';
import '../network/api_client.dart';
import '../storage/stockage_jetons.dart';

/// Surchargé au démarrage (`ProviderScope.overrides`) et dans les tests.
final configProvider = Provider<Config>((ref) => throw UnimplementedError('configProvider'));

final stockageJetonsProvider = Provider<StockageJetons>((_) => const StockageJetons());

/// Utilisateur connecté, déduit de l'état d'authentification (`null` si non connecté ou session sous clé).
final sessionProvider = Provider<AsyncValue<Session?>>((ref) => switch (ref.watch(authControllerProvider)) {
      EtatInconnu() => const AsyncLoading(),
      Connecte(:final session) => AsyncData(session),
      _ => const AsyncData(null),
    });

Dio _dio(Config config) => Dio(BaseOptions(
      baseUrl: config.apiUrl,
      connectTimeout: const Duration(seconds: 10),
      receiveTimeout: const Duration(seconds: 30),
    ));

/// Appels `/auth/*` : sans jeton ni rafraîchissement automatique.
final dioPublicProvider = Provider<Dio>((ref) => _dio(ref.watch(configProvider)));

/// Appels de l'API : jeton d'accès ajouté, et sur un 401 un rafraîchissement puis un seul nouvel essai.
final dioProvider = Provider<Dio>((ref) {
  final dio = _dio(ref.watch(configProvider));
  dio.interceptors.add(QueuedInterceptorsWrapper(
    onRequest: (options, handler) {
      final jeton = ref.read(sessionProvider).valueOrNull?.jetonAcces;
      if (jeton != null) options.headers['Authorization'] = 'Bearer $jeton';
      handler.next(options);
    },
    onError: (erreur, handler) async {
      final requete = erreur.requestOptions;
      if (erreur.response?.data case {'code': final String code, 'detail': final String message}
          when AuthFailure.definitifs.contains(code)) {
        await ref.read(authControllerProvider.notifier).sessionFermee(message);
        handler.next(erreur);
        return;
      }
      if (erreur.response?.statusCode != 401 || requete.extra['nouvelEssai'] == true) {
        handler.next(erreur);
        return;
      }
      if (!await ref.read(authControllerProvider.notifier).rafraichir()) {
        handler.next(erreur);
        return;
      }
      final jeton = ref.read(sessionProvider).valueOrNull?.jetonAcces;
      try {
        handler.resolve(await dio.fetch(requete
          ..extra['nouvelEssai'] = true
          ..headers['Authorization'] = 'Bearer $jeton'));
      } on DioException catch (e) {
        handler.next(e);
      }
    },
  ));
  return dio;
});

final apiClientProvider = Provider<ApiClient>((ref) => ApiClient(ref.watch(dioProvider)));
