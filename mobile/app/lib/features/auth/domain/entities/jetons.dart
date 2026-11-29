/// Jetons Keycloak remis par le backend (`/auth/*`).
class Jetons {
  const Jetons({required this.jetonAcces, this.jetonRafraichissement, this.expireDans, this.jetonAppareil});

  final String jetonAcces;
  final String? jetonRafraichissement;

  /// Jeton de la session d'appareil (ADR 0029), après une connexion par numéro ou une réouverture : c'est lui que
  /// le coffre du code conserve, car il ne dépend pas des délais de session Keycloak.
  final String? jetonAppareil;

  /// Durée de validité du jeton d'accès, en secondes.
  final int? expireDans;
}
