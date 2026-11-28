import '../../../avance/data/models/avance_model.dart';
import '../../domain/entities/changement_vehicule.dart';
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

class ChangementVehiculeModel extends ChangementVehicule {
  const ChangementVehiculeModel({
    required super.date,
    required super.depuisApplication,
    super.ancienneImmatriculation,
    super.ancienLibelle,
    super.nouvelleImmatriculation,
    super.nouveauLibelle,
  });

  factory ChangementVehiculeModel.fromJson(Map<String, dynamic> j) => ChangementVehiculeModel(
        date: DateTime.parse(j['date'] as String).toLocal(),
        depuisApplication: j['origine'] == 'APPLICATION',
        ancienneImmatriculation: j['ancienneImmatriculation'] as String?,
        ancienLibelle: j['ancienLibelle'] as String?,
        nouvelleImmatriculation: j['nouvelleImmatriculation'] as String?,
        nouveauLibelle: j['nouveauLibelle'] as String?,
      );
}

class HistoriqueModel extends Historique {
  const HistoriqueModel({required super.avances, required super.remboursements, super.changementsVehicule});

  factory HistoriqueModel.fromJson(Map<String, dynamic> j) => HistoriqueModel(
        avances: AvanceModel.liste(j['avances'] ?? const []),
        remboursements: ((j['remboursements'] ?? const []) as List)
            .map((e) => RemboursementModel.fromJson(e as Map<String, dynamic>))
            .toList(),
        changementsVehicule: ((j['changementsVehicule'] ?? const []) as List)
            .map((e) => ChangementVehiculeModel.fromJson(e as Map<String, dynamic>))
            .toList(),
      );
}
