import '../../../../core/network/api_client.dart';
import '../../domain/entities/jetons.dart';

/// [_client] n'ajoute aucun jeton et ne rafraîchit rien (sinon un refus du rafraîchissement relancerait un
/// rafraîchissement) ; [_clientConnecte] sert au seul choix du mot de passe, qui exige d'être connecté.
class AuthRemoteDatasource {
  const AuthRemoteDatasource(this._client, this._clientConnecte);

  final ApiClient _client;
  final ApiClient _clientConnecte;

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

  Future<void> demanderCode(String telephone) => _client.post('/auth/otp/demande', {'telephone': telephone});

  Future<Jetons> verifierCode(String telephone, String code) async =>
      _jetons(await _client.post('/auth/otp/verification', {'telephone': telephone, 'code': code}));

  Future<Jetons> rafraichir(String jeton) async =>
      _jetons(await _client.post('/auth/rafraichissement', {'jetonRafraichissement': jeton}));

  Future<void> deconnecter(String jeton) => _client.post('/auth/deconnexion', {'jetonRafraichissement': jeton});

  Future<void> definirMotDePasse(String motDePasse) => _clientConnecte.post('/auth/mot-de-passe', {'motDePasse': motDePasse});

  Future<void> motDePasseOublie(String email) => _client.post('/auth/mot-de-passe-oublie', {'email': email});
}
