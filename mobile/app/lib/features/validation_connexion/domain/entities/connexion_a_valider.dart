/// Connexion sur un nouveau téléphone, vue par son valideur (ADR 0017). Le téléphone est masqué.
class ConnexionAValider {
  const ConnexionAValider({
    required this.id,
    required this.nom,
    required this.telephone,
    required this.chauffeur,
    required this.creeLe,
    required this.expireLe,
    this.appareil,
  });

  final String id;
  final String nom;
  final String telephone;

  /// Chauffeur (sinon prospecteur).
  final bool chauffeur;
  final String? appareil;
  final DateTime creeLe;
  final DateTime expireLe;
}
