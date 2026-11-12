import '../entities/session.dart';

/// Connexion OIDC (Keycloak, PKCE). Abstraite pour pouvoir être simulée dans les tests.
abstract class AuthRepository {
  Session? get courante;

  Stream<Session?> get sessions;

  Future<void> initialiser();

  /// Message de la dernière initialisation en échec (Keycloak injoignable, retour de connexion refusé), sinon `null`.
  String? get erreurInitialisation;

  Future<void> connecter();

  Future<void> deconnecter();
}
