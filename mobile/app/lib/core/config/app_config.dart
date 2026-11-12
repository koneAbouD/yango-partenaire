import 'package:flutter/foundation.dart';

/// Configuration injectée à la compilation (`--dart-define`), sans secret : l'application est un client
/// OIDC public (PKCE).
class Config {
  const Config({
    required this.apiUrl,
    required this.issuer,
    required this.clientId,
    required this.redirectUri,
    required this.postLogoutRedirectUri,
  });

  /// Application mobile (chauffeurs, gestionnaires) : client `partenaire-mobile`, connexion par téléphone + SMS.
  /// Sans `--dart-define`, vise la machine de développement : `10.0.2.2` depuis l'émulateur Android,
  /// `localhost` depuis le simulateur iOS.
  factory Config.mobile() => Config(
        apiUrl: const bool.hasEnvironment('API_URL')
            ? const String.fromEnvironment('API_URL')
            : 'http://$_hoteDev:8080/api/v1',
        issuer: const bool.hasEnvironment('OIDC_ISSUER')
            ? const String.fromEnvironment('OIDC_ISSUER')
            : 'http://$_hoteDev:8180/realms/partenaire',
        clientId: 'partenaire-mobile',
        redirectUri: 'ci.tmk.partenaire:/oauth2redirect',
        postLogoutRedirectUri: 'ci.tmk.partenaire:/logout',
      );

  /// Back-office Flutter Web : client `partenaire-backoffice`. Servi derrière le même Nginx que l'API,
  /// il appelle `/api/v1` sur sa propre origine (pas de CORS).
  factory Config.backoffice(Uri origine) => Config(
        apiUrl: const bool.hasEnvironment('API_URL')
            ? const String.fromEnvironment('API_URL')
            : _sur(origine, '/api/v1'),
        issuer: const String.fromEnvironment('OIDC_ISSUER', defaultValue: 'http://localhost:8180/realms/partenaire'),
        clientId: 'partenaire-backoffice',
        redirectUri: _sur(origine, '${_base(origine)}redirect.html'),
        postLogoutRedirectUri: _sur(origine, _base(origine)),
      );

  final String apiUrl;
  final String issuer;
  final String clientId;
  final String redirectUri;
  final String postLogoutRedirectUri;

  static String get _hoteDev => !kIsWeb && defaultTargetPlatform == TargetPlatform.android ? '10.0.2.2' : 'localhost';

  /// Adresse sur la même origine que la page, sans sa requête ni son fragment (`#/route` du routeur).
  /// `Uri.replace(query: null)` ne les retire pas : `null` y signifie « inchangé ».
  static String _sur(Uri origine, String chemin) =>
      Uri(scheme: origine.scheme, host: origine.host, port: origine.port, path: chemin).toString();

  static String _base(Uri origine) {
    final chemin = origine.path;
    return chemin.endsWith('/') ? chemin : chemin.substring(0, chemin.lastIndexOf('/') + 1);
  }
}
