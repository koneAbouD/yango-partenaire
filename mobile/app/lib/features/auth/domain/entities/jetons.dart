/// Jetons Keycloak remis par le backend (`/auth/*`).
class Jetons {
  const Jetons({required this.jetonAcces, this.jetonRafraichissement, this.expireDans});

  final String jetonAcces;
  final String? jetonRafraichissement;

  /// Durée de validité du jeton d'accès, en secondes.
  final int? expireDans;
}
