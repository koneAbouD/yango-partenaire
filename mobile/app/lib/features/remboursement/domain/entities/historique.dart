import '../../../avance/domain/entities/avance.dart';
import 'changement_vehicule.dart';
import 'remboursement.dart';

class Historique {
  const Historique({required this.avances, required this.remboursements, this.changementsVehicule = const []});

  final List<Avance> avances;
  final List<Remboursement> remboursements;

  /// Du plus récent au plus ancien.
  final List<ChangementVehicule> changementsVehicule;
}
