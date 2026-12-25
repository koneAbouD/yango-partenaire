import '../../../../core/network/api_client.dart';
import '../../domain/entities/numero_a_verifier.dart';
import '../models/changement_numero_models.dart';

class ChangementNumeroRemoteDatasource {
  const ChangementNumeroRemoteDatasource(this._client);

  final ApiClient _client;

  static const _moi = '/chauffeurs/moi/changement-numero';
  static const _gestion = '/changements-numero';

  /// 204 : aucune demande.
  Future<DemandeNumeroModel?> maDemande() async {
    final corps = await _client.get(_moi);
    return corps is Map<String, dynamic> ? DemandeNumeroModel.fromJson(corps) : null;
  }

  Future<DemandeNumeroModel> demander(String telephone, String jetonAppareil, String appareilId) async =>
      DemandeNumeroModel.fromJson(await _client.post(_moi, {
        'nouveauTelephone': telephone,
        'jetonAppareil': jetonAppareil,
        'appareilId': appareilId,
      }) as Map<String, dynamic>);

  Future<void> annuler() => _client.delete(_moi);

  Future<void> creerPour(String chauffeurId, String telephone) =>
      _client.post('/chauffeurs/$chauffeurId/changement-numero', {'nouveauTelephone': telephone});

  Future<List<NumeroAVerifierModel>> aVerifier() async => ((await _client.get(_gestion)) as List)
      .map((e) => NumeroAVerifierModel.fromJson(e as Map<String, dynamic>))
      .toList();

  Future<void> accepter(String id, VerificationNumero v) => _client.post('$_gestion/$id/acceptation', {
        'ancienNumero': v.ancienConfirme ? 'CONFIRME' : 'INJOIGNABLE',
        'identiteVerifiee': v.identiteVerifiee,
        'motif': v.motif,
        'numeroDicte': v.numeroDicte,
      });

  Future<void> refuser(String id, String motif) => _client.post('$_gestion/$id/refus', {'motif': motif});
}
