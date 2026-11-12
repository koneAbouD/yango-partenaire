import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/error/exception.dart';
import 'package:partenaire/core/error/failure.dart';
import 'package:partenaire/core/network/api_client.dart';

import '../../helpers/support.dart';

void main() {
  test('un problème RFC 7807 devient une ApiException avec son code', () async {
    final serveur = FauxServeur()
      ..reponses['POST /avances'] = (422, {
        'title': 'CREDIT_INSUFFISANT', 'status': 422, 'code': 'CREDIT_INSUFFISANT',
        'detail': 'Crédit disponible : 10000 FCFA (plafond 10000 FCFA)',
      });

    await expectLater(
      clientSimule(serveur).post('/avances', {'montant': 12000}),
      throwsA(isA<ApiException>()
          .having((e) => e.code, 'code', 'CREDIT_INSUFFISANT')
          .having((e) => e.message, 'message', contains('10000'))),
    );
  });

  test('conversion des exceptions en Failure', () {
    expect(Failure.depuis(const ApiException(401, 'x')), isA<AuthFailure>());
    expect(Failure.depuis(const ApiException(403, 'x')), isA<AccesRefuseFailure>());
    expect(Failure.depuis(const ApiException(404, 'Avance introuvable')).message, 'Avance introuvable');
    expect(Failure.depuis(const ApiException(422, 'Trop', code: 'TROP_PERCU')),
        isA<ServerFailure>().having((f) => f.code, 'code', 'TROP_PERCU'));
    expect(Failure.depuis(const NetworkException()), isA<NetworkFailure>());
    expect(Failure.depuis(StateError('?')), isA<UnknownFailure>());
  });

  test('clé d\'idempotence aléatoire de 32 caractères', () {
    expect(ApiClient.nouvelleCle(), hasLength(32));
    expect(ApiClient.nouvelleCle(), isNot(ApiClient.nouvelleCle()));
  });
}
