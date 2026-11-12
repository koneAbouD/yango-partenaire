import 'package:oidc/oidc.dart';
import 'package:oidc_default_store/oidc_default_store.dart';

import '../../../../core/config/app_config.dart';
import '../../domain/entities/session.dart';
import '../../domain/repositories/auth_repository.dart';

/// Implémentation OIDC (paquet `oidc`, Android, iOS et Web).
class AuthRepositoryImpl implements AuthRepository {
  AuthRepositoryImpl(Config config)
      : _manager = OidcUserManager.lazy(
          discoveryDocumentUri: OidcUtils.getOpenIdConfigWellKnownUri(Uri.parse(config.issuer)),
          clientCredentials: OidcClientAuthentication.none(clientId: config.clientId),
          store: OidcDefaultStore(),
          settings: OidcUserManagerSettings(
            redirectUri: Uri.parse(config.redirectUri),
            postLogoutRedirectUri: Uri.parse(config.postLogoutRedirectUri),
            scope: const ['openid', 'profile', 'offline_access'],
            uiLocales: const ['fr'],
          ),
        );

  final OidcUserManager _manager;

  Session? _depuis(OidcUser? utilisateur) {
    final jeton = utilisateur?.token.accessToken;
    return jeton == null ? null : Session.depuisJeton(jeton);
  }

  @override
  Session? get courante => _depuis(_manager.currentUser);

  @override
  Stream<Session?> get sessions => _manager.userChanges().map(_depuis);

  @override
  Future<void> initialiser() => _manager.init();

  @override
  Future<void> connecter() async {
    await _manager.loginAuthorizationCodeFlow();
  }

  @override
  Future<void> deconnecter() => _manager.logout();
}
