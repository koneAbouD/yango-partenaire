/// Connexion à valider : nouveau téléphone (ADR 0017) ou code oublié (ADR 0041, administrateurs). Le téléphone est masqué.
class ConnexionAValider {
  const ConnexionAValider({
    required this.id,
    required this.nom,
    required this.telephone,
    required this.chauffeur,
    required this.creeLe,
    required this.expireLe,
    this.appareil,
    this.codeOublie = false,
    this.ancienTelephone = false,
  });

  final String id;
  final String nom;
  final String telephone;

  /// Chauffeur (sinon prospecteur).
  final bool chauffeur;
  final String? appareil;
  final DateTime creeLe;
  final DateTime expireLe;

  /// Demande de nouveau code d'accès.
  final bool codeOublie;

  /// Téléphone déjà utilisé, remplacé depuis par un autre (ADR 0042).
  final bool ancienTelephone;
}
