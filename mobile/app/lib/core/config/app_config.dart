import 'package:flutter/foundation.dart';


/// Configuration injectée à la compilation (`--dart-define`), sans secret : l'application ne parle qu'au backend,
/// qui seul échange avec Keycloak (ADR 0013).
class Config {
  const Config({required this.apiUrl, required this.codeAcces});

  /// Application mobile (chauffeurs, prospecteurs, gestionnaires). Sans `--dart-define`, elle vise le backend de
  /// la machine de développement (port 8082) : `10.0.2.2` depuis l'émulateur Android, `localhost` sinon.
  factory Config.mobile() => Config(
        apiUrl: const bool.hasEnvironment('API_URL')
            ? const String.fromEnvironment('API_URL')
            : 'http://$_hoteDev:8082/api/v1',
        codeAcces: true,
      );

  /// Back-office Flutter Web, servi derrière le même Nginx que l'API : il appelle `/api/v1` sur sa propre
  /// origine (pas de CORS).
  factory Config.backoffice(Uri origine) => Config(
        apiUrl: const bool.hasEnvironment('API_URL')
            ? const String.fromEnvironment('API_URL')
            : _sur(origine, '/api/v1'),
        codeAcces: false,
      );

  final String apiUrl;

  /// Code d'accès local (et biométrie) pour rouvrir la session : sur mobile seulement, comme VTC Manager.
  final bool codeAcces;

  static String get _hoteDev => !kIsWeb && defaultTargetPlatform == TargetPlatform.android ? '10.0.2.2' : 'localhost';

  /// Adresse sur la même origine que la page, sans sa requête ni son fragment (`#/route` du routeur).
  static String _sur(Uri origine, String chemin) =>
      Uri(scheme: origine.scheme, host: origine.host, port: origine.port, path: chemin).toString();
}
