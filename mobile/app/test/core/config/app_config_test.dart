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
}
