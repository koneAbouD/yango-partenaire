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
  factory Config.mobile() => const Config(
        apiUrl: String.fromEnvironment('API_URL', defaultValue: 'http://10.0.2.2:8080/api/v1'),
        issuer: String.fromEnvironment('OIDC_ISSUER', defaultValue: 'http://10.0.2.2:8180/realms/partenaire'),
        clientId: 'partenaire-mobile',
        redirectUri: 'ci.tmk.partenaire:/oauth2redirect',
        postLogoutRedirectUri: 'ci.tmk.partenaire:/logout',
      );

  /// Back-office Flutter Web : client `partenaire-backoffice`. Servi derrière le même Nginx que l'API,
  /// il appelle `/api/v1` sur sa propre origine (pas de CORS).
  factory Config.backoffice(Uri origine) => Config(
        apiUrl: const bool.hasEnvironment('API_URL')
            ? const String.fromEnvironment('API_URL')
            : origine.replace(path: '/api/v1', query: null, fragment: null).toString(),
        issuer: const String.fromEnvironment('OIDC_ISSUER', defaultValue: 'http://localhost:8180/realms/partenaire'),
        clientId: 'partenaire-backoffice',
        redirectUri: origine.replace(path: '${_base(origine)}redirect.html', query: null, fragment: null).toString(),
        postLogoutRedirectUri: origine.replace(path: _base(origine), query: null, fragment: null).toString(),
      );

  final String apiUrl;
  final String issuer;
  final String clientId;
  final String redirectUri;
  final String postLogoutRedirectUri;

  static String _base(Uri origine) {
    final chemin = origine.path;
    return chemin.endsWith('/') ? chemin : chemin.substring(0, chemin.lastIndexOf('/') + 1);
  }
}
