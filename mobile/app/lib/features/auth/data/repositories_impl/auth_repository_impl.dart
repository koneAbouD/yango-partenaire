import 'package:flutter/foundation.dart';
import 'package:oidc/oidc.dart';
import 'package:oidc_default_store/oidc_default_store.dart';

import '../../../../core/config/app_config.dart';
import '../../../../core/error/failure.dart';
import '../../domain/entities/session.dart';
import '../../domain/repositories/auth_repository.dart';

/// Implémentation OIDC (paquet `oidc`, Android, iOS et Web).
class AuthRepositoryImpl implements AuthRepository {
  AuthRepositoryImpl(Config config)
      : _issuer = config.issuer,
        _manager = OidcUserManager.lazy(
          discoveryDocumentUri: OidcUtils.getOpenIdConfigWellKnownUri(Uri.parse(config.issuer)),
          clientCredentials: OidcClientAuthentication.none(clientId: config.clientId),
          store: OidcDefaultStore(),
          settings: OidcUserManagerSettings(
            redirectUri: Uri.parse(config.redirectUri),
            postLogoutRedirectUri: Uri.parse(config.postLogoutRedirectUri),
            // `offline_access` (session longue) seulement sur mobile : le client back-office ne l'autorise pas, et un
            // jeton hors ligne n'a pas sa place dans un navigateur.
            scope: kIsWeb ? const ['openid', 'profile'] : const ['openid', 'profile', 'offline_access'],
            uiLocales: const ['fr'],
            // Web : redirection dans la même page. Le mode par défaut ouvre un nouvel onglet, que les navigateurs
            // bloquent quand l'ouverture n'est pas immédiate après le clic.
            options: const OidcPlatformSpecificOptions(
              web: OidcPlatformSpecificOptions_Web(
                navigationMode: OidcPlatformSpecificOptions_Web_NavigationMode.samePage,
              ),
            ),
          ),
        );

  final OidcUserManager _manager;
  final String _issuer;
  bool _initialise = false;
  String? _erreur;

  @override
  String? get erreurInitialisation => _erreur;

  Session? _depuis(OidcUser? utilisateur) {
    final jeton = utilisateur?.token.accessToken;
    return jeton == null ? null : Session.depuisJeton(jeton);
  }

  @override
  Session? get courante => _depuis(_manager.currentUser);

  @override
  Stream<Session?> get sessions => _manager.userChanges().map(_depuis);

  /// Lit la configuration de Keycloak et restaure la session. En cas d'échec, l'application démarre quand même :
  /// la connexion réessaie et affiche l'adresse du service injoignable.
  @override
  Future<void> initialiser() async {
    try {
      await _manager.init();
      _initialise = true;
      _erreur = null;
    } on OidcException catch (e) {
      // Réponse de Keycloak refusée (retour de connexion invalide, client mal configuré…), pas un problème réseau.
      debugPrint('Initialisation OIDC : $e');
      throw ServerFailure(_erreur = 'Connexion refusée par le service d\'authentification : ${e.message}');
    } catch (e) {
      debugPrint('Initialisation OIDC : $e');
      throw NetworkFailure(_erreur = 'Service de connexion injoignable ($_issuer). Vérifiez que Keycloak est '
          'démarré et que l\'application a été compilée avec la bonne adresse.');
    }
  }

  @override
  Future<void> connecter() async {
    if (!_initialise) await initialiser();
    // Sur le web, la page est quittée puis rechargée : `originalUri` est la page où revenir.
    await _manager.loginAuthorizationCodeFlow(originalUri: kIsWeb ? Uri.base : null);
  }

  @override
  Future<void> deconnecter() => _manager.logout(originalUri: kIsWeb ? Uri.base : null);
}
