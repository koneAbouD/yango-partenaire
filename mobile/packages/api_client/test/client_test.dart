import 'dart:convert';
import 'dart:typed_data';

import 'package:api_client/api_client.dart';
import 'package:dio/dio.dart';
import 'package:test/test.dart';

/// Adaptateur Dio qui répond depuis une table « méthode chemin » → (statut, corps).
class FauxServeur implements HttpClientAdapter {
  final Map<String, (int, Object?)> reponses = {};
  final List<RequestOptions> requetes = [];

  @override
  Future<ResponseBody> fetch(RequestOptions options, Stream<Uint8List>? requestStream, Future<void>? cancelFuture) async {
    requetes.add(options);
    final (statut, corps) = reponses['${options.method} ${options.path}'] ?? (404, null);
    return ResponseBody.fromString(corps == null ? '' : jsonEncode(corps), statut, headers: {
      Headers.contentTypeHeader: [statut >= 400 ? 'application/problem+json' : 'application/json'],
    });
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  late FauxServeur serveur;
  late PartenaireApi api;

  setUp(() {
    serveur = FauxServeur();
    api = PartenaireApi(Dio(BaseOptions(baseUrl: 'http://api.test/api/v1'))..httpClientAdapter = serveur);
  });

  test('lit la situation du chauffeur', () async {
    serveur.reponses['GET /chauffeurs/moi/situation'] = (200, {
      'chauffeurId': 'c1', 'nom': 'Awa Koné', 'niveau': 'BRONZE', 'plafond': 10000, 'encours': 4000,
      'enAttente': 0, 'creditDisponible': 6000, 'prochaineEcheance': '2026-11-11T10:00:00Z',
      'montantProchaineEcheance': 4000, 'retenueAutomatiqueActive': true, 'soldeYango': 1500, 'points': 0,
      'motifsBlocage': <String>[],
    });

    final situation = await api.maSituation();

    expect(situation.creditDisponible, 6000);
    expect(situation.prochaineEcheance!.toUtc(), DateTime.utc(2026, 11, 11, 10));
    expect(situation.bloque, isFalse);
  });

  test("envoie la clé d'idempotence avec une demande d'avance", () async {
    serveur.reponses['POST /avances'] = (201, {
      'id': 'a1', 'chauffeurId': 'c1', 'montant': 5000, 'statut': 'DEMANDEE', 'niveau': 'BRONZE',
      'demandeeLe': '2026-11-09T10:00:00Z', 'echeances': <Object>[],
    });

    final avance = await api.demanderAvance(5000, cle: 'cle-123');

    expect(avance.statut, StatutAvance.demandee);
    expect(serveur.requetes.single.headers['Idempotency-Key'], 'cle-123');
    expect(serveur.requetes.single.data, {'montant': 5000});
  });

  test('convertit un problème RFC 7807 en ErreurApi', () async {
    serveur.reponses['POST /avances'] = (422, {
      'type': 'urn:partenaire:erreur:CREDIT_INSUFFISANT', 'title': 'CREDIT_INSUFFISANT', 'status': 422,
      'detail': 'Crédit disponible : 10000 FCFA (plafond 10000 FCFA)', 'code': 'CREDIT_INSUFFISANT',
    });

    expect(
      () => api.demanderAvance(12000, cle: 'k'),
      throwsA(isA<ErreurApi>()
          .having((e) => e.code, 'code', 'CREDIT_INSUFFISANT')
          .having((e) => e.message, 'message', contains('10000'))),
    );
  });

  test('reste dû calculé sur les échéances non annulées', () async {
    serveur.reponses['GET /avances/a1'] = (200, {
      'id': 'a1', 'chauffeurId': 'c1', 'montant': 9000, 'statut': 'PARTIELLEMENT_REMBOURSEE', 'niveau': 'OR',
      'demandeeLe': '2026-11-09T10:00:00Z',
      'echeances': [
        {'id': 'e1', 'rang': 1, 'montant': 4500, 'montantRembourse': 4500, 'dateEcheance': '2026-11-11T10:00:00Z', 'statut': 'SOLDEE'},
        {'id': 'e2', 'rang': 2, 'montant': 4500, 'montantRembourse': 1000, 'dateEcheance': '2026-11-14T10:00:00Z', 'statut': 'PARTIELLEMENT_REMBOURSEE'},
      ],
    });

    final avance = await api.avance('a1');

    expect(avance.resteDu, 3500);
    expect(avance.statut.ouverte, isTrue);
  });

  test("filtre de la file de validation et erreur réseau", () async {
    serveur.reponses['GET /avances'] = (200, <Object>[]);
    await api.avances(statut: 'DEMANDEE');
    expect(serveur.requetes.single.queryParameters, {'statut': 'DEMANDEE', 'limite': 100});

    expect(() => api.tableauDeBord(), throwsA(isA<ErreurApi>().having((e) => e.statut, 'statut', 404)));
    expect(PartenaireApi.nouvelleCle(), hasLength(32));
  });
}
