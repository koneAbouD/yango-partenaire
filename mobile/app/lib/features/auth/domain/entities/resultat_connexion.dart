import 'jetons.dart';

/// Connexion par numéro sur un téléphone jamais vu, en attente de validation (ADR 0017).
class DemandeValidation {
  const DemandeValidation({
    required this.demandeId,
    required this.jetonSuivi,
    required this.parGestion,
    required this.expireLe,
    this.nomValideur,
  });

  final String demandeId;

  /// Remis à la création seulement : il permet au téléphone, et à lui seul, de récupérer la session.
  final String jetonSuivi;

  /// Validée par un gestionnaire (chauffeur sans prospecteur, prospecteur sans superviseur).
  final bool parGestion;

  /// Prospecteur ou superviseur valideur ; `null` pour la gestion.
  final String? nomValideur;
  final DateTime expireLe;
}

/// Issue d'une connexion par numéro, ou du suivi d'une demande.
sealed class ResultatConnexion {
  const ResultatConnexion();
}

class SessionOuverte extends ResultatConnexion {
  const SessionOuverte(this.jetons);

  final Jetons jetons;
}

class ValidationAttendue extends ResultatConnexion {
  const ValidationAttendue(this.demande);

  final DemandeValidation demande;
}
