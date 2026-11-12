import '../../../../core/network/api_client.dart';
import '../models/situation_chauffeur_model.dart';

class SituationRemoteDatasource {
  const SituationRemoteDatasource(this._client);

  final ApiClient _client;

  Future<SituationChauffeurModel> situation(String chauffeur) async =>
      SituationChauffeurModel.fromJson(await _client.get('/chauffeurs/$chauffeur/situation') as Map<String, dynamic>);
}
