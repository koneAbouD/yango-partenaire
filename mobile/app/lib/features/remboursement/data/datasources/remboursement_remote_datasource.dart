import '../../../../core/network/api_client.dart';
import '../models/remboursement_model.dart';

class RemboursementRemoteDatasource {
  const RemboursementRemoteDatasource(this._client);

  final ApiClient _client;

  Future<HistoriqueModel> historique(String chauffeur) async =>
      HistoriqueModel.fromJson(await _client.get('/chauffeurs/$chauffeur/historique') as Map<String, dynamic>);

  Future<RemboursementModel> encaisserEspeces(String chauffeurId, int montant, String? reference, String cle) async =>
      RemboursementModel.fromJson(await _client.post('/remboursements',
          {'chauffeurId': chauffeurId, 'montant': montant, 'reference': ?reference},
          {'Idempotency-Key': cle}) as Map<String, dynamic>);
}
