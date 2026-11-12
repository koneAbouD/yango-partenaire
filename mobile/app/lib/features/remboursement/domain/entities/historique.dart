import '../../../avance/domain/entities/avance.dart';
import 'remboursement.dart';

class Historique {
  const Historique({required this.avances, required this.remboursements});

  final List<Avance> avances;
  final List<Remboursement> remboursements;
}
