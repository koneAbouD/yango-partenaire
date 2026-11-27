import '../../../../core/network/api_client.dart';
import '../models/connexion_a_valider_model.dart';

/// [_base] : `/prospecteurs/me/demandes-connexion` pour le prospecteur, `/demandes-connexion` pour la gestion.
class ValidationConnexionRemoteDatasource {
  const ValidationConnexionRemoteDatasource(this._client, this._base);

  final ApiClient _client;
  final String _base;

  Future<List<ConnexionAValiderModel>> enAttente() async => ((await _client.get(_base)) as List)
      .map((e) => ConnexionAValiderModel.fromJson(e as Map<String, dynamic>))
      .toList();

  Future<void> decider(String id, {required bool accepter}) =>
      _client.post('$_base/$id/${accepter ? 'acceptation' : 'refus'}');
}
