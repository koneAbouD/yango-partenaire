import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/error/failure.dart';
import 'package:partenaire/features/avance/data/datasources/avance_remote_datasource.dart';
import 'package:partenaire/features/avance/data/repositories_impl/avance_repository_impl.dart';
import 'package:partenaire/features/avance/domain/entities/statut_avance.dart';

import '../../../helpers/support.dart';

void main() {
  late FauxServeur serveur;
  late AvanceRepositoryImpl repository;

  setUp(() {
    serveur = FauxServeur();
    repository = AvanceRepositoryImpl(AvanceRemoteDatasource(clientSimule(serveur)));
  });

  test("demande d'avance avec la clé d'idempotence", () async {
    serveur.reponses['POST /avances'] = (201, avance('a1', 'DEMANDEE'));

    final resultat = await repository.demander(5000, cle: 'cle-123');

    expect(resultat.isRight(), isTrue);
    expect(serveur.requetes.single.headers['Idempotency-Key'], 'cle-123');
    expect(serveur.requetes.single.data, {'montant': 5000});
  });

  test('un refus du serveur devient une ServerFailure, sans exception', () async {
    serveur.reponses['POST /avances'] = (422, {'code': 'CREDIT_INSUFFISANT', 'detail': 'Crédit disponible : 10000 FCFA'});

    final resultat = await repository.demander(12000, cle: 'k');

    expect(resultat.getLeft().toNullable(),
        isA<ServerFailure>().having((f) => f.code, 'code', 'CREDIT_INSUFFISANT'));
  });

  test('reste dû calculé sur les échéances non annulées', () async {
    serveur.reponses['GET /avances/a1'] = (200, avance('a1', 'PARTIELLEMENT_REMBOURSEE', montant: 9000, echeances: [
      {'id': 'e1', 'rang': 1, 'montant': 4500, 'montantRembourse': 4500, 'dateEcheance': '2026-11-11T10:00:00Z', 'statut': 'SOLDEE'},
      {'id': 'e2', 'rang': 2, 'montant': 4500, 'montantRembourse': 1000, 'dateEcheance': '2026-11-14T10:00:00Z', 'statut': 'PARTIELLEMENT_REMBOURSEE'},
    ]));

    final a = await repository.avance('a1').ouEchec();

    expect(a.resteDu, 3500);
    expect(a.statut, StatutAvance.partiellementRemboursee);
    expect(a.statut.ouverte, isTrue);
  });

  test('file de validation filtrée par statut', () async {
    serveur.reponses['GET /avances'] = (200, <Object>[]);

    await repository.avances(statut: 'DEMANDEE');

    expect(serveur.requetes.single.queryParameters, {'statut': 'DEMANDEE', 'limite': 100});
  });
}
