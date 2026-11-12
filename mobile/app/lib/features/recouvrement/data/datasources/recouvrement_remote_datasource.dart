import '../../../../core/network/api_client.dart';
import '../models/recouvrement_models.dart';

class RecouvrementRemoteDatasource {
  const RecouvrementRemoteDatasource(this._client);

  final ApiClient _client;

  Future<List<DetteEnRetardModel>> dettesEnRetard() async => ((await _client.get('/dettes/en-retard')) as List)
      .map((e) => DetteEnRetardModel.fromJson(e as Map<String, dynamic>))
      .toList();

  Future<TableauDeBordModel> tableauDeBord() async =>
      TableauDeBordModel.fromJson(await _client.get('/rapports/tableau-de-bord') as Map<String, dynamic>);
}
