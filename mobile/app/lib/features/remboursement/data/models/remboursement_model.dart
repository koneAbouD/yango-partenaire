import '../../../avance/data/models/avance_model.dart';
import '../../domain/entities/historique.dart';
import '../../domain/entities/remboursement.dart';

class RemboursementModel extends Remboursement {
  const RemboursementModel({
    required super.id,
    required super.chauffeurId,
    required super.montant,
    required super.canal,
    required super.date,
    super.reference,
  });

  factory RemboursementModel.fromJson(Map<String, dynamic> j) => RemboursementModel(
        id: j['id'] as String,
        chauffeurId: j['chauffeurId'] as String,
        montant: (j['montant'] as num).toInt(),
        canal: j['canal'] as String,
        date: DateTime.parse(j['date'] as String).toLocal(),
        reference: j['reference'] as String?,
      );
}

class HistoriqueModel extends Historique {
  const HistoriqueModel({required super.avances, required super.remboursements});

  factory HistoriqueModel.fromJson(Map<String, dynamic> j) => HistoriqueModel(
        avances: AvanceModel.liste(j['avances'] ?? const []),
        remboursements: ((j['remboursements'] ?? const []) as List)
            .map((e) => RemboursementModel.fromJson(e as Map<String, dynamic>))
            .toList(),
      );
}
