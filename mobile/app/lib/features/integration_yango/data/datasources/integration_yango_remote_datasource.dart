import '../../../../core/network/api_client.dart';
import '../models/etat_integration_model.dart';

class IntegrationYangoRemoteDatasource {
  const IntegrationYangoRemoteDatasource(this._client);

  final ApiClient _client;

  Future<EtatIntegrationModel> etat() async =>
      EtatIntegrationModel.fromJson(await _client.get('/yango/sync') as Map<String, dynamic>);

  Future<void> forcer(String flux, bool complete) => _client.post('/yango/sync/$flux', null, null, {'complete': complete});

  Future<void> relancer(String id) => _client.post('/yango/operations/$id/relance');
}
