import '../../../../core/network/api_client.dart';
import '../models/avance_model.dart';

class AvanceRemoteDatasource {
  const AvanceRemoteDatasource(this._client);

  final ApiClient _client;

  Future<AvanceModel> demander(int montant, String cle, {String? chauffeurId}) async =>
      AvanceModel.fromJson(await _client.post('/avances', {'chauffeurId': ?chauffeurId, 'montant': montant},
          {'Idempotency-Key': cle}) as Map<String, dynamic>);

  Future<AvanceModel> avance(String id) async =>
      AvanceModel.fromJson(await _client.get('/avances/$id') as Map<String, dynamic>);

  Future<List<AvanceModel>> mesAvances() async =>
      AvanceModel.liste(await _client.get('/avances/mes-avances')).cast<AvanceModel>();

  Future<List<AvanceModel>> avances({String? statut, String? chauffeurId, int limite = 100}) async => AvanceModel.liste(
          await _client.get('/avances', query: {'statut': ?statut, 'chauffeurId': ?chauffeurId, 'limite': limite}))
      .cast<AvanceModel>();

  Future<AvanceModel> decider(String id, {required bool valider, String? motif}) async => AvanceModel.fromJson(
      await _client.post('/avances/$id/validation', {'decision': valider ? 'VALIDER' : 'REFUSER', 'motif': ?motif})
          as Map<String, dynamic>);

  Future<AvanceModel> annuler(String id, String motif) async =>
      AvanceModel.fromJson(await _client.post('/avances/$id/annulation', {'motif': motif}) as Map<String, dynamic>);

  Future<AvanceModel> contentieux(String id, String motif) async =>
      AvanceModel.fromJson(await _client.post('/avances/$id/contentieux', {'motif': motif}) as Map<String, dynamic>);
}
