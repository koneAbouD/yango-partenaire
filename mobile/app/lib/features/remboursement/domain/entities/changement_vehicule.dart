/// Un changement de véhicule de l'historique : depuis l'application (le chauffeur) ou chez Yango (Control room).
class ChangementVehicule {
  const ChangementVehicule({
    required this.date,
    required this.depuisApplication,
    this.ancienneImmatriculation,
    this.ancienLibelle,
    this.nouvelleImmatriculation,
    this.nouveauLibelle,
  });

  final DateTime date;
  final bool depuisApplication;
  final String? ancienneImmatriculation;
  final String? ancienLibelle;
  final String? nouvelleImmatriculation;
  final String? nouveauLibelle;

  /// Véhicule retiré par Yango sans qu'un autre soit lié.
  bool get retrait => nouvelleImmatriculation == null && nouveauLibelle == null;
}
