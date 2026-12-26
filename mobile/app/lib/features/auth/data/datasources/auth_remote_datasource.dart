import '../../../../core/network/api_client.dart';
import '../../domain/entities/jetons.dart';
import '../../domain/entities/resultat_connexion.dart';

/// [_client] n'ajoute aucun jeton et ne rafraîchit rien (sinon un refus du rafraîchissement relancerait un
/// rafraîchissement). Il ne dépend pas de la session : aucun cycle Riverpod avec l'intercepteur de `dioProvider`.
class AuthRemoteDatasource {
  const AuthRemoteDatasource(this._client);

  final ApiClient _client;

  static Jetons _jetons(dynamic corps) {
    final j = corps as Map<String, dynamic>;
    return Jetons(
      jetonAcces: j['jetonAcces'] as String,
      jetonRafraichissement: j['jetonRafraichissement'] as String?,
      expireDans: (j['expireDans'] as num?)?.toInt(),
      jetonAppareil: j['jetonAppareil'] as String?,
    );
  }

  Future<Jetons> connecter(String identifiant, String motDePasse) async =>
      _jetons(await _client.post('/auth/connexion', {'identifiant': identifiant, 'motDePasse': motDePasse}));

  /// 200 : la session (téléphone déjà validé) ; 202 : une demande à faire valider (ADR 0017).
  static ResultatConnexion _resultat(dynamic corps, {String? jetonSuivi}) {
    final j = corps as Map<String, dynamic>;
    if (j['jetonAcces'] != null) return SessionOuverte(_jetons(j));
    return ValidationAttendue(DemandeValidation(
      demandeId: j['demandeId'] as String,
      jetonSuivi: (j['jetonSuivi'] as String?) ?? jetonSuivi ?? '',
      parGestion: j['valideur'] == 'GESTION',
      nomValideur: j['nomValideur'] as String?,
      expireLe: DateTime.parse(j['expireLe'] as String).toLocal(),
      codeOublie: j['motif'] == 'CODE_OUBLIE',
    ));
  }

  Future<ResultatConnexion> connecterParTelephone(String telephone, String appareilId, String appareil,
          {bool codeOublie = false}) async =>
      _resultat(await _client.post('/auth', {
        'telephone': telephone,
        'appareilId': appareilId,
        'appareil': appareil,
        if (codeOublie) 'codeOublie': true,
      }));

  Future<ResultatConnexion> suivreDemande(DemandeValidation demande) async => _resultat(
      await _client.post('/auth/demandes/${demande.demandeId}/suivi', {'jetonSuivi': demande.jetonSuivi}),
      jetonSuivi: demande.jetonSuivi);

  Future<Jetons> rafraichir(String jeton) async =>
      _jetons(await _client.post('/auth/rafraichissement', {'jetonRafraichissement': jeton}));

  Future<Jetons> rouvrirSurAppareil(String jetonAppareil, String appareilId) async => _jetons(await _client
      .post('/auth/appareil/reouverture', {'jetonAppareil': jetonAppareil, 'appareilId': appareilId}));

  Future<void> deconnecter(String jeton, {String? jetonAppareil}) => _client.post('/auth/deconnexion',
      {'jetonRafraichissement': jeton, 'jetonAppareil': ?jetonAppareil});

  Future<void> motDePasseOublie(String email) => _client.post('/auth/mot-de-passe-oublie', {'email': email});
}
