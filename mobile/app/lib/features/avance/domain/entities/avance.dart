import 'echeance.dart';
import 'statut_avance.dart';

/// Avance de recharge : une dette dès que la recharge Yango est confirmée.
class Avance {
  const Avance({
    required this.id,
    required this.chauffeurId,
    required this.montant,
    required this.statut,
    required this.niveau,
    required this.demandeeLe,
    this.dateEcheance,
    this.demandeePar,
    this.premiereValidationPar,
    this.motifRefus,
    this.motifEchec,
    this.echeances = const [],
  });

  final String id;
  final String chauffeurId;
  final int montant;
  final StatutAvance statut;
  final String niveau;
  final DateTime demandeeLe;
  final DateTime? dateEcheance;
  final String? demandeePar;
  final String? premiereValidationPar;
  final String? motifRefus;
  final String? motifEchec;
  final List<Echeance> echeances;

  int get resteDu => echeances.where((e) => e.statut != 'ANNULEE').fold(0, (total, e) => total + e.restant);
}
