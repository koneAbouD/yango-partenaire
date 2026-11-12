import '../../../avance/domain/entities/statut_avance.dart';

class DetteEnRetard {
  const DetteEnRetard({
    required this.avanceId,
    required this.chauffeurId,
    required this.nom,
    required this.statut,
    required this.restant,
    required this.plusAncienneEcheance,
    required this.joursRetard,
    required this.contentieuxPropose,
    this.telephone,
  });

  final String avanceId;
  final String chauffeurId;
  final String nom;
  final StatutAvance statut;
  final int restant;
  final DateTime plusAncienneEcheance;
  final int joursRetard;
  final bool contentieuxPropose;
  final String? telephone;
}
