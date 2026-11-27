import '../../../../core/network/api_client.dart';
import '../../domain/entities/jetons.dart';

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
    );
  }

  Future<Jetons> connecter(String identifiant, String motDePasse) async =>
      _jetons(await _client.post('/auth/connexion', {'identifiant': identifiant, 'motDePasse': motDePasse}));

  Future<Jetons> connecterParTelephone(String telephone) async =>
      _jetons(await _client.post('/auth', {'telephone': telephone}));

  Future<Jetons> rafraichir(String jeton) async =>
      _jetons(await _client.post('/auth/rafraichissement', {'jetonRafraichissement': jeton}));

  Future<void> deconnecter(String jeton) => _client.post('/auth/deconnexion', {'jetonRafraichissement': jeton});

  Future<void> motDePasseOublie(String email) => _client.post('/auth/mot-de-passe-oublie', {'email': email});
}
