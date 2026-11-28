import '../../../../core/network/api_client.dart';
import '../../../prospection/domain/entities/vehicule_apporte.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/entities/modification_chauffeur.dart';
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

  /// Renvoie l'identifiant du dossier créé (suivi dans « Inscriptions »).
  Future<String> ajouter(NouveauChauffeur c) async =>
      ((await _client.post('/chauffeurs', c.versApi())) as Map<String, dynamic>)['id'] as String;

  Future<List<VehiculeParc>> vehicules(String texte) async =>
      ((await _client.get('/vehicules', query: {if (texte.isNotEmpty) 'q': texte})) as List)
          .map((e) => VehiculeParc.fromJson(e as Map<String, dynamic>))
          .toList();

  Future<VehiculeParc> ajouterVehicule(VehiculeApporte v, String? chauffeurId) async => VehiculeParc.fromJson(
      await _client.post('/vehicules', {'vehicule': v.toJson(), 'chauffeurId': ?chauffeurId}) as Map<String, dynamic>);

  Future<FicheChauffeurModel> modifier(String id, ModificationChauffeur m) async =>
      FicheChauffeurModel.fromJson(await _client.patch('/chauffeurs/$id', m.versApi()) as Map<String, dynamic>);

  Future<FicheChauffeurModel> modifierCredit(String id, int? plafond, bool retenue) async => FicheChauffeurModel.fromJson(
      await _client.patch('/chauffeurs/$id/credit', {'plafondPersonnalise': plafond, 'retenueAutorisee': retenue})
          as Map<String, dynamic>);
}
