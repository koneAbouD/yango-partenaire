import '../../domain/entities/vehicule.dart';

class VehiculeModel extends Vehicule {
  const VehiculeModel({super.immatriculation, super.marque, super.modele});

  factory VehiculeModel.fromJson(Map<String, dynamic> j) => VehiculeModel(
    immatriculation: j['immatriculation'] as String?,
    marque: j['marque'] as String?,
    modele: j['modele'] as String?,
  );
}
