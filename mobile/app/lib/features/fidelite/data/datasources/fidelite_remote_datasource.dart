import '../../../../core/network/api_client.dart';
import '../../domain/entities/fidelite.dart';
import '../../domain/entities/niveau.dart';
import '../../domain/entities/promotion.dart';
import '../models/fidelite_models.dart';

class FideliteRemoteDatasource {
  const FideliteRemoteDatasource(this._client);

  final ApiClient _client;

  Future<Fidelite> maFidelite() async =>
      fideliteDepuis(await _client.get('/chauffeurs/moi/fidelite') as Map<String, dynamic>);

  Future<Recompense> echangerPoints(int lots) async =>
      recompenseDepuis(await _client.post('/chauffeurs/moi/points/echange', {'lots': lots}) as Map<String, dynamic>);

  Future<List<Promotion>> promotions() async =>
      ((await _client.get('/promotions')) as List).map((e) => promotionDepuis(e as Map<String, dynamic>)).toList();

  Future<Promotion> creerPromotion(NouvellePromotion p) async => promotionDepuis(await _client
      .post('/promotions', {'code': p.code, 'libelle': p.libelle, 'definition': p.definition()}) as Map<String, dynamic>);

  Future<Promotion> activerPromotion(String id, bool actif) async =>
      promotionDepuis(await _client.patch('/promotions/$id/activation', {'actif': actif}) as Map<String, dynamic>);

  Future<List<Recompense>> recompenses(String? statut) async =>
      recompensesDepuis(await _client.get('/recompenses', query: {'statut': ?statut}));

  Future<Recompense> deciderRecompense(String id, bool accepter, String? motif) async => recompenseDepuis(
      await _client.post('/recompenses/$id/validation', {'accepter': accepter, 'motif': ?motif}) as Map<String, dynamic>);

  Future<List<Niveau>> niveaux() async =>
      ((await _client.get('/niveaux')) as List).map((e) => niveauDepuis(e as Map<String, dynamic>)).toList();

  Future<Niveau> modifierNiveau(Niveau n) async =>
      niveauDepuis(await _client.put('/niveaux/${n.code}', n.versApi()) as Map<String, dynamic>);
}
