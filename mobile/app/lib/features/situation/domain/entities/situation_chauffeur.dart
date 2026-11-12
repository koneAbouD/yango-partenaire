/// Situation de crédit d'un chauffeur (section 9).
class SituationChauffeur {
  const SituationChauffeur({
    required this.chauffeurId,
    required this.nom,
    required this.niveau,
    required this.plafond,
    required this.encours,
    required this.enAttente,
    required this.creditDisponible,
    required this.montantProchaineEcheance,
    required this.retenueAutomatiqueActive,
    this.prochaineEcheance,
    this.soldeYango,
    this.points = 0,
    this.motifsBlocage = const [],
  });

  final String chauffeurId;
  final String nom;
  final String niveau;
  final int plafond;
  final int encours;
  final int enAttente;
  final int creditDisponible;
  final DateTime? prochaineEcheance;
  final int montantProchaineEcheance;
  final bool retenueAutomatiqueActive;
  final int? soldeYango;
  final int points;
  final List<String> motifsBlocage;

  bool get bloque => motifsBlocage.isNotEmpty;
}
