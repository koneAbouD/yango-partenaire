import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/config/app_config.dart';

void main() {
  test('back-office : adresses sur la même origine, sans la route ni la requête de la page', () {
    // Retour de Keycloak : la page est rechargée sur la route du routeur (fragment) avec des paramètres.
    final config = Config.backoffice(Uri.parse('http://localhost/backoffice/?v=2#/gestion/avances'));

    expect(config.apiUrl, 'http://localhost/api/v1');
    expect(config.redirectUri, 'http://localhost/backoffice/redirect.html');
    expect(config.postLogoutRedirectUri, 'http://localhost/backoffice/');
  });

  test('back-office : le port de la page est conservé', () {
    final config = Config.backoffice(Uri.parse('http://localhost:5050/#/connexion'));

    expect(config.apiUrl, 'http://localhost:5050/api/v1');
    expect(config.redirectUri, 'http://localhost:5050/redirect.html');
  });
}
