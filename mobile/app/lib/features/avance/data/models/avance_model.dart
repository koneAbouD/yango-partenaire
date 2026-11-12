import '../../domain/entities/avance.dart';
import '../../domain/entities/echeance.dart';
import '../../domain/entities/statut_avance.dart';

class EcheanceModel extends Echeance {
  const EcheanceModel({
    required super.id,
    required super.rang,
    required super.montant,
    required super.montantRembourse,
    required super.dateEcheance,
    required super.statut,
  });

  factory EcheanceModel.fromJson(Map<String, dynamic> j) => EcheanceModel(
        id: j['id'] as String,
        rang: (j['rang'] as num).toInt(),
        montant: (j['montant'] as num).toInt(),
        montantRembourse: (j['montantRembourse'] as num? ?? 0).toInt(),
        dateEcheance: DateTime.parse(j['dateEcheance'] as String).toLocal(),
        statut: j['statut'] as String,
      );
}

class AvanceModel extends Avance {
  const AvanceModel({
    required super.id,
    required super.chauffeurId,
    required super.montant,
    required super.statut,
    required super.niveau,
    required super.demandeeLe,
    super.dateEcheance,
    super.demandeePar,
    super.premiereValidationPar,
    super.motifRefus,
    super.motifEchec,
    super.echeances,
  });

  factory AvanceModel.fromJson(Map<String, dynamic> j) => AvanceModel(
        id: j['id'] as String,
        chauffeurId: j['chauffeurId'] as String,
        montant: (j['montant'] as num).toInt(),
        statut: StatutAvance.depuis(j['statut'] as String),
        niveau: j['niveau'] as String,
        demandeeLe: DateTime.parse(j['demandeeLe'] as String).toLocal(),
        dateEcheance: j['dateEcheance'] == null ? null : DateTime.parse(j['dateEcheance'] as String).toLocal(),
        demandeePar: j['demandeePar'] as String?,
        premiereValidationPar: j['premiereValidationPar'] as String?,
        motifRefus: j['motifRefus'] as String?,
        motifEchec: j['motifEchec'] as String?,
        echeances: ((j['echeances'] ?? const []) as List)
            .map((e) => EcheanceModel.fromJson(e as Map<String, dynamic>))
            .toList(),
      );

  static List<Avance> liste(dynamic data) =>
      (data as List).map((e) => AvanceModel.fromJson(e as Map<String, dynamic>)).toList();
}
