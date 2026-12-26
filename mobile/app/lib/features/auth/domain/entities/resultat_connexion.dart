import 'jetons.dart';

/// Connexion par numéro en attente de validation : téléphone jamais vu (ADR 0017) ou code oublié (ADR 0041).
class DemandeValidation {
  const DemandeValidation({
    required this.demandeId,
    required this.jetonSuivi,
    required this.parGestion,
    required this.expireLe,
    this.nomValideur,
    this.codeOublie = false,
  });

  final String demandeId;

  /// Remis à la création seulement : il permet au téléphone, et à lui seul, de récupérer la session.
  final String jetonSuivi;

  /// Validée par un gestionnaire (chauffeur sans prospecteur, prospecteur sans superviseur).
  final bool parGestion;

  /// Prospecteur ou superviseur valideur ; `null` pour la gestion.
  final String? nomValideur;
  final DateTime expireLe;

  /// Nouveau code d'accès demandé : un administrateur valide.
  final bool codeOublie;

  /// Conservée dans le stockage sécurisé du téléphone pendant l'attente d'un nouveau code.
  Map<String, Object?> versJson() => {
        'demandeId': demandeId,
        'jetonSuivi': jetonSuivi,
        'parGestion': parGestion,
        'nomValideur': nomValideur,
        'expireLe': expireLe.toUtc().toIso8601String(),
        'codeOublie': codeOublie,
      };

  static DemandeValidation depuisJson(Map<String, dynamic> j) => DemandeValidation(
        demandeId: j['demandeId'] as String,
        jetonSuivi: j['jetonSuivi'] as String,
        parGestion: j['parGestion'] as bool,
        nomValideur: j['nomValideur'] as String?,
        expireLe: DateTime.parse(j['expireLe'] as String).toLocal(),
        codeOublie: j['codeOublie'] as bool,
      );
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
