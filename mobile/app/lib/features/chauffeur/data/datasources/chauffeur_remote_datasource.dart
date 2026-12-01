import '../../../../core/network/api_client.dart';
import '../../../prospection/domain/entities/vehicule_apporte.dart';
import '../../../vehicule/data/models/vehicule_model.dart';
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

  Future<List<VehiculeParc>> vehicules(String texte, {int limite = 200}) async =>
      ((await _client.get('/vehicules', query: {if (texte.isNotEmpty) 'q': texte, 'limite': limite})) as List)
          .map((e) => VehiculeParc.fromJson(e as Map<String, dynamic>))
          .toList();

  Future<VehiculeParc> ajouterVehicule(VehiculeApporte v, String? chauffeurId) async => VehiculeParc.fromJson(
      await _client.post('/vehicules', {'vehicule': v.toJson(), 'chauffeurId': ?chauffeurId}) as Map<String, dynamic>);

  Future<FicheVehicule> ficheVehicule(String yangoCarId) async => FicheVehicule.fromJson(
      await _client.get('/vehicules/${Uri.encodeComponent(yangoCarId)}') as Map<String, dynamic>);

  Future<FicheVehicule> modifierVehicule(String yangoCarId, ModificationVehicule m) async => FicheVehicule.fromJson(
      await _client.patch('/vehicules/${Uri.encodeComponent(yangoCarId)}', m.versApi()) as Map<String, dynamic>);

  /// 204 (corps vide) : aucun véhicule.
  Future<VehiculeModel?> vehiculeDe(String id) async {
    final corps = await _client.get('/chauffeurs/$id/vehicule');
    return corps is Map<String, dynamic> ? VehiculeModel.fromJson(corps) : null;
  }

  Future<VehiculeModel> affecterVehicule(String id, String immatriculation) async => VehiculeModel.fromJson(
      await _client.put('/chauffeurs/$id/vehicule', {'immatriculation': immatriculation}) as Map<String, dynamic>);

  Future<IdentiteChauffeur> identite(String id) async =>
      IdentiteChauffeur.fromJson(await _client.get('/chauffeurs/$id/identite') as Map<String, dynamic>);

  Future<FicheChauffeurModel> modifier(String id, ModificationChauffeur m) async =>
      FicheChauffeurModel.fromJson(await _client.patch('/chauffeurs/$id', m.versApi()) as Map<String, dynamic>);

  Future<FicheChauffeurModel> modifierCredit(String id, int? plafond, bool retenue) async => FicheChauffeurModel.fromJson(
      await _client.patch('/chauffeurs/$id/credit', {'plafondPersonnalise': plafond, 'retenueAutorisee': retenue})
          as Map<String, dynamic>);
}
