import 'dart:convert';

/// Utilisateur connecté, déduit du jeton d'accès Keycloak.
class Session {
  Session({required this.jetonAcces, required this.roles, required this.nom, this.telephone});

  /// Lit `realm_access.roles`, `preferred_username` et `telephone` dans le jeton (sans le vérifier :
  /// la vérification est faite par le backend).
  factory Session.depuisJeton(String jeton) {
    final morceaux = jeton.split('.');
    final charge = morceaux.length == 3
        ? jsonDecode(utf8.decode(base64Url.decode(base64Url.normalize(morceaux[1])))) as Map<String, dynamic>
        : <String, dynamic>{};
    final acces = charge['realm_access'] as Map<String, dynamic>?;
    return Session(
      jetonAcces: jeton,
      roles: ((acces?['roles'] ?? const []) as List).cast<String>().toSet(),
      nom: (charge['name'] ?? charge['preferred_username'] ?? '') as String,
      telephone: charge['telephone'] as String?,
    );
  }

  final String jetonAcces;
  final Set<String> roles;
  final String nom;
  final String? telephone;

  bool get estAdmin => roles.contains('ADMIN');
  bool get estGestion => estAdmin || roles.contains('GESTIONNAIRE') || roles.contains('SUPERVISEUR');
  bool get estChauffeur => roles.contains('CHAUFFEUR');
  bool get estProspecteur => roles.contains('PROSPECTEUR');
}
