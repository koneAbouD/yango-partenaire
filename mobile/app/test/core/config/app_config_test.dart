import 'package:flutter/foundation.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/config/app_config.dart';

void main() {
  test('back-office : API sur la même origine, sans la route ni la requête de la page, et sans code d\'accès', () {
    final config = Config.backoffice(Uri.parse('http://localhost/backoffice/?v=2#/gestion/avances'));

    expect(config.apiUrl, 'http://localhost/api/v1');
    expect(config.codeAcces, isFalse);
  });

  test('back-office : le port de la page est conservé', () {
    expect(Config.backoffice(Uri.parse('http://localhost:5050/#/connexion')).apiUrl, 'http://localhost:5050/api/v1');
  });

  test('mobile : code d\'accès obligatoire', () {
    expect(Config.mobile().codeAcces, isTrue);
  });

  test('mobile : API_URL l\'emporte sur DEV_HOST, sans barre finale', () {
    expect(Config.mobile(apiUrl: 'https://api.exemple.ci/api/v1/', hoteDev: '192.168.1.10').apiUrl,
        'https://api.exemple.ci/api/v1');
  });

  test('mobile : DEV_HOST vise le backend de développement sur le port 8084', () {
    expect(Config.mobile(apiUrl: '', hoteDev: ' 192.168.1.10 ').apiUrl, 'http://192.168.1.10:8084/api/v1');
  });

  test('mobile : en debug sans définition, 10.0.2.2 sur Android et localhost ailleurs', () {
    debugDefaultTargetPlatformOverride = TargetPlatform.android;
    expect(Config.mobile(apiUrl: '', hoteDev: '', release: false).apiUrl, 'http://10.0.2.2:8084/api/v1');
    debugDefaultTargetPlatformOverride = TargetPlatform.iOS;
    expect(Config.mobile(apiUrl: '', hoteDev: '', release: false).apiUrl, 'http://localhost:8084/api/v1');
    debugDefaultTargetPlatformOverride = null;
  });

  test('mobile : une release sans API_URL refuse de démarrer', () {
    expect(() => Config.mobile(apiUrl: '', hoteDev: '', release: true), throwsStateError);
  });
}
