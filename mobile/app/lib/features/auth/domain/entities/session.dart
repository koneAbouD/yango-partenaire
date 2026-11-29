import 'dart:convert';

import 'nom_salutation.dart';

/// Utilisateur connecté, déduit du jeton d'accès Keycloak.
class Session {
  /// Client Keycloak qui porte les rôles de l'application dans le realm partagé avec VTC Manager (ADR 0013) :
  /// les rôles du realm, propres à VTC, ne donnent aucun droit ici.
  static const clientRoles = 'partenaire-backend';

  Session({required this.jetonAcces, required this.roles, required this.nom, this.salutation, this.telephone});

  /// Lit `resource_access.partenaire-backend.roles`, le nom et `telephone` dans le jeton (sans le vérifier :
  /// la vérification est faite par le backend).
  factory Session.depuisJeton(String jeton) {
    final charge = _charge(jeton);
    final acces = (charge['resource_access'] as Map<String, dynamic>?)?[clientRoles] as Map<String, dynamic>?;
    return Session(
      jetonAcces: jeton,
      roles: ((acces?['roles'] ?? const []) as List).cast<String>().toSet(),
      nom: (charge['name'] ?? charge['preferred_username'] ?? '') as String,
      salutation: _salutation(charge),
      telephone: charge['telephone'] as String?,
    );
  }

  /// Nom des salutations (premier prénom puis nom) lu dans le jeton, sans ouvrir de session.
  static String? salutationDuJeton(String? jeton) => jeton == null ? null : _salutation(_charge(jeton));

  static Map<String, dynamic> _charge(String jeton) {
    final morceaux = jeton.split('.');
    if (morceaux.length != 3) return <String, dynamic>{};
    try {
      return jsonDecode(utf8.decode(base64Url.decode(base64Url.normalize(morceaux[1])))) as Map<String, dynamic>;
    } on FormatException {
      return <String, dynamic>{};
    }
  }

  static String? _salutation(Map<String, dynamic> charge) =>
      nomSalutation(prenom: charge['given_name'] as String?, nom: charge['family_name'] as String?);

  final String jetonAcces;
  final Set<String> roles;
  final String nom;

  /// Premier prénom puis nom (« Abou Koné »), `null` si le jeton ne les porte pas.
  final String? salutation;
  final String? telephone;

  bool get estAdmin => roles.contains('ADMIN');
  bool get estGestion => estAdmin || roles.contains('GESTIONNAIRE') || roles.contains('SUPERVISEUR');
  bool get estChauffeur => roles.contains('CHAUFFEUR');
  bool get estProspecteur => roles.contains('PROSPECTEUR');
}
