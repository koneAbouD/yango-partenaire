/// Changement de numéro à vérifier par un administrateur (ADR 0037). Le nouveau numéro n'est pas transmis : le chauffeur
/// doit le dicter.
class NumeroAVerifier {
  const NumeroAVerifier({
    required this.id,
    required this.chauffeurId,
    required this.nom,
    required this.ancienTelephone,
    required this.parGestion,
    required this.prospecteur,
    required this.enCours,
    required this.creeLe,
    required this.expireLe,
    required this.essaisRestants,
    this.dernierChangement,
  });

  final String id;
  final String chauffeurId;
  final String nom;
  final String ancienTelephone;

  /// Créée au back-office, pour un chauffeur sans accès à l'application.
  final bool parGestion;

  /// Le numéro est aussi celui d'un compte prospecteur, qui suivra.
  final bool prospecteur;
  final bool enCours;
  final DateTime creeLe;
  final DateTime expireLe;
  final int essaisRestants;

  /// Précédent changement de ce chauffeur : à l'administrateur de juger s'il est trop récent.
  final DateTime? dernierChangement;
}

/// Ce que l'administrateur a vérifié au téléphone avant d'accepter.
class VerificationNumero {
  const VerificationNumero({
    required this.ancienConfirme,
    required this.numeroDicte,
    this.identiteVerifiee = false,
    this.motif,
  });

  /// `true` : confirmé à l'ancien numéro ; `false` : ancien numéro injoignable.
  final bool ancienConfirme;
  final String numeroDicte;
  final bool identiteVerifiee;
  final String? motif;
}
