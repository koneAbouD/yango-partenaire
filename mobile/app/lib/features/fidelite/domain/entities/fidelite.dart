/// Espace fidélité du chauffeur (section 5) : niveau et progression, points, promotions en cours, parrainage.
class Fidelite {
  const Fidelite({
    required this.niveau,
    required this.niveauSuivant,
    required this.seuilNiveauSuivant,
    required this.coursesDuMois,
    required this.points,
    required this.pointsParEchange,
    required this.valeurEchange,
    required this.promotions,
    required this.recompenses,
    required this.codeParrainage,
    required this.filleuls,
  });

  final String niveau;
  final String? niveauSuivant;
  final int? seuilNiveauSuivant;
  final int coursesDuMois;
  final int points;
  final int pointsParEchange;
  final int valeurEchange;
  final List<PromotionEnCours> promotions;
  final List<Recompense> recompenses;
  final String codeParrainage;
  final int filleuls;

  /// Nombre de lots échangeables avec le solde actuel.
  int get lotsDisponibles => pointsParEchange <= 0 ? 0 : points ~/ pointsParEchange;

  double get progressionNiveau =>
      seuilNiveauSuivant == null || seuilNiveauSuivant == 0 ? 1 : (coursesDuMois / seuilNiveauSuivant!).clamp(0, 1);
}

class PromotionEnCours {
  const PromotionEnCours({
    required this.code,
    required this.libelle,
    required this.recurrence,
    required this.metrique,
    required this.progression,
    required this.objectif,
    required this.recompense,
    required this.typeGain,
  });

  final String code;
  final String libelle;
  final String recurrence;
  final String metrique;
  final int progression;
  final int objectif;
  final int recompense;
  final String typeGain;

  bool get atteint => progression >= objectif;
}

enum StatutRecompense {
  enAttente('EN_ATTENTE', 'À valider'),
  validee('VALIDEE', 'Validée'),
  versementEnCours('VERSEMENT_EN_COURS', 'Versement en cours'),
  versee('VERSEE', 'Versée'),
  refusee('REFUSEE', 'Refusée'),
  echec('ECHEC', 'Échec');

  const StatutRecompense(this.code, this.libelle);

  final String code;
  final String libelle;

  static StatutRecompense depuis(String code) => values.firstWhere((s) => s.code == code, orElse: () => echec);
}

class Recompense {
  const Recompense({
    required this.id,
    required this.chauffeurId,
    required this.type,
    required this.periode,
    required this.montant,
    required this.points,
    required this.statut,
    required this.libelle,
    required this.creeLe,
    this.motif,
  });

  final String id;
  final String chauffeurId;
  final String type;
  final String periode;
  final int montant;
  final int points;
  final StatutRecompense statut;
  final String libelle;
  final DateTime creeLe;
  final String? motif;
}
