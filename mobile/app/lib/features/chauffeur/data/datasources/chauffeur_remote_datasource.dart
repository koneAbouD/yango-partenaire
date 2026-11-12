import '../../../../core/network/api_client.dart';
import '../models/fiche_chauffeur_model.dart';

class ChauffeurRemoteDatasource {
  const ChauffeurRemoteDatasource(this._client);

  final ApiClient _client;

  Future<List<FicheChauffeurModel>> rechercher(String texte, {int limite = 50}) async =>
      ((await _client.get('/chauffeurs', query: {if (texte.isNotEmpty) 'q': texte, 'limite': limite})) as List)
          .map((e) => FicheChauffeurModel.fromJson(e as Map<String, dynamic>))
          .toList();

  Future<FicheChauffeurModel> fiche(String id) async =>
      FicheChauffeurModel.fromJson(await _client.get('/chauffeurs/$id') as Map<String, dynamic>);

  Future<FicheChauffeurModel> modifierCredit(String id, int? plafond, bool retenue) async => FicheChauffeurModel.fromJson(
      await _client.patch('/chauffeurs/$id/credit', {'plafondPersonnalise': plafond, 'retenueAutorisee': retenue})
          as Map<String, dynamic>);
}
