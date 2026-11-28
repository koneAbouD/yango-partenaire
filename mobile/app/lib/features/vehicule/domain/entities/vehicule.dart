/// Véhicule lié au chauffeur chez Yango.
class Vehicule {
  const Vehicule({this.immatriculation, this.marque, this.modele});

  final String? immatriculation;
  final String? marque;
  final String? modele;

  /// « Toyota Corolla », ou `null` si Yango ne renseigne ni marque ni modèle.
  String? get libelle {
    final texte = [marque, modele].where((v) => v != null && v.trim().isNotEmpty).join(' ');
    return texte.isEmpty ? null : texte;
  }
}
