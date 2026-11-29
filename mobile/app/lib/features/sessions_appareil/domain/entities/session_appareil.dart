/// Session d'un téléphone (ADR 0029), vue par la gestion.
class SessionAppareil {
  const SessionAppareil({
    required this.id,
    required this.active,
    required this.creeLe,
    required this.utiliseeLe,
    required this.expireLe,
    this.appareil,
    this.revoqueeLe,
    this.motifRevocation,
  });

  final String id;

  /// Libellé du téléphone (« Android », « iPhone »).
  final String? appareil;
  final bool active;
  final DateTime creeLe;
  final DateTime utiliseeLe;
  final DateTime expireLe;
  final DateTime? revoqueeLe;
  final String? motifRevocation;

  String get libelleMotif => switch (motifRevocation) {
        'NOUVELLE_CONNEXION' => 'remplacée par une connexion sur un autre téléphone',
        'DECONNEXION' => 'déconnexion',
        'GESTION' => 'fermée par la gestion',
        'REUTILISATION' => 'jeton copié détecté',
        'AUTRE_APPAREIL' => 'jeton présenté par un autre téléphone',
        'EXPIREE' => 'expirée faute d\'utilisation',
        'COMPTE_INACTIF' => 'compte inactif',
        null => 'expirée',
        final autre => autre,
      };
}
