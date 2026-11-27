import '../../../../core/network/api_client.dart';
import '../models/vehicule_model.dart';

class VehiculeRemoteDatasource {
  const VehiculeRemoteDatasource(this._client);

  final ApiClient _client;

  /// 204 (corps vide) : aucun véhicule.
  Future<VehiculeModel?> monVehicule() async {
    final corps = await _client.get('/chauffeurs/moi/vehicule');
    return corps is Map<String, dynamic> ? VehiculeModel.fromJson(corps) : null;
  }

  Future<VehiculeModel> changer(String immatriculation) async => VehiculeModel.fromJson(
    await _client.put('/chauffeurs/moi/vehicule', {'immatriculation': immatriculation}) as Map<String, dynamic>,
  );
}
