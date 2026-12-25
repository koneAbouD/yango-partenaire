import '../../domain/entities/demande_numero.dart';
import '../../domain/entities/numero_a_verifier.dart';

class DemandeNumeroModel extends DemandeNumero {
  const DemandeNumeroModel({
    required super.statut,
    required super.nouveauTelephoneMasque,
    required super.creeLe,
    required super.expireLe,
    super.motif,
  });

  factory DemandeNumeroModel.fromJson(Map<String, dynamic> j) => DemandeNumeroModel(
        statut: StatutDemandeNumero.depuis(j['statut'] as String),
        nouveauTelephoneMasque: j['nouveauTelephoneMasque'] as String,
        creeLe: DateTime.parse(j['creeLe'] as String).toLocal(),
        expireLe: DateTime.parse(j['expireLe'] as String).toLocal(),
        motif: j['motif'] as String?,
      );
}

class NumeroAVerifierModel extends NumeroAVerifier {
  const NumeroAVerifierModel({
    required super.id,
    required super.chauffeurId,
    required super.nom,
    required super.ancienTelephone,
    required super.parGestion,
    required super.prospecteur,
    required super.enCours,
    required super.creeLe,
    required super.expireLe,
    required super.essaisRestants,
    super.dernierChangement,
  });

  factory NumeroAVerifierModel.fromJson(Map<String, dynamic> j) => NumeroAVerifierModel(
        id: j['id'] as String,
        chauffeurId: j['chauffeurId'] as String,
        nom: j['nom'] as String,
        ancienTelephone: j['ancienTelephone'] as String,
        parGestion: j['origine'] == 'GESTION',
        prospecteur: j['prospecteur'] as bool? ?? false,
        enCours: j['enCours'] as bool? ?? false,
        creeLe: DateTime.parse(j['creeLe'] as String).toLocal(),
        expireLe: DateTime.parse(j['expireLe'] as String).toLocal(),
        essaisRestants: (j['essaisRestants'] as num).toInt(),
        dernierChangement: DateTime.tryParse(j['dernierChangement'] as String? ?? '')?.toLocal(),
      );
}
