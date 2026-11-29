import '../../../../core/network/api_client.dart';
import '../models/session_appareil_model.dart';

class SessionAppareilRemoteDatasource {
  const SessionAppareilRemoteDatasource(this._client);

  final ApiClient _client;

  Future<List<SessionAppareilModel>> lister(String telephone) async =>
      ((await _client.get('/sessions-appareil', query: {'telephone': telephone})) as List)
          .map((e) => SessionAppareilModel.fromJson(e as Map<String, dynamic>))
          .toList();

  Future<void> revoquer(String id) => _client.post('/sessions-appareil/$id/revocation');
}
