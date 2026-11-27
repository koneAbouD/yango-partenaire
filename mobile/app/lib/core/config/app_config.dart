import 'package:flutter/foundation.dart';


/// Configuration injectée à la compilation (`--dart-define`), sans secret : l'application ne parle qu'au backend,
/// qui seul échange avec Keycloak (ADR 0013).
class Config {
  const Config({required this.apiUrl, required this.codeAcces});

  /// Application mobile (chauffeurs, prospecteurs, gestionnaires), comme VTC Manager. L'adresse de l'API se
  /// résout, par ordre de priorité :
  ///   1. `--dart-define=API_URL=https://…/api/v1` : adresse complète ;
  ///   2. `--dart-define=DEV_HOST=192.168.x.x` : hôte seul, backend de développement sur le port 8084
  ///      (vrai téléphone : IP du Mac, ou `localhost` derrière `adb reverse`, voir `run_device.sh`) ;
  ///   3. build release : `API_URL` est obligatoire, l'application refuse de démarrer sans ;
  ///   4. build debug : backend de la machine de développement, `10.0.2.2` depuis l'émulateur Android,
  ///      `localhost` sinon (simulateur iOS).
  factory Config.mobile({
    String apiUrl = const String.fromEnvironment('API_URL'),
    String hoteDev = const String.fromEnvironment('DEV_HOST'),
    bool release = kReleaseMode,
  }) {
    final String url;
    if (apiUrl.trim().isNotEmpty) {
      url = apiUrl.trim();
    } else if (hoteDev.trim().isNotEmpty) {
      url = 'http://${hoteDev.trim()}:$_portDev/api/v1';
    } else if (release) {
      throw StateError('API_URL manquant : construire avec --dart-define=API_URL=https://…/api/v1');
    } else {
      url = 'http://$_hoteDev:$_portDev/api/v1';
    }
    return Config(apiUrl: _sansBarreFinale(url), codeAcces: true);
  }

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

  /// Port du backend de développement (`BACKEND_PORT` de `~/Projets/Infrastructures/partenaire/.env`) : 8080 est Keycloak, 8081 VTC Manager.
  static const _portDev = 8084;

  static String get _hoteDev => !kIsWeb && defaultTargetPlatform == TargetPlatform.android ? '10.0.2.2' : 'localhost';

  static String _sansBarreFinale(String url) => url.endsWith('/') ? url.substring(0, url.length - 1) : url;

  /// Adresse sur la même origine que la page, sans sa requête ni son fragment (`#/route` du routeur).
  static String _sur(Uri origine, String chemin) =>
      Uri(scheme: origine.scheme, host: origine.host, port: origine.port, path: chemin).toString();
}
