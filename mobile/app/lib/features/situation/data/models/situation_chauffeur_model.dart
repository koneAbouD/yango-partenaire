import '../../domain/entities/situation_chauffeur.dart';

class SituationChauffeurModel extends SituationChauffeur {
  const SituationChauffeurModel({
    required super.chauffeurId,
    required super.nom,
    required super.niveau,
    required super.plafond,
    required super.encours,
    required super.enAttente,
    required super.creditDisponible,
    required super.montantProchaineEcheance,
    required super.retenueAutomatiqueActive,
    super.prochaineEcheance,
    super.soldeYango,
    super.points,
    super.motifsBlocage,
  });

  factory SituationChauffeurModel.fromJson(Map<String, dynamic> j) => SituationChauffeurModel(
        chauffeurId: j['chauffeurId'] as String,
        nom: (j['nom'] ?? '') as String,
        niveau: j['niveau'] as String,
        plafond: (j['plafond'] as num).toInt(),
        encours: (j['encours'] as num).toInt(),
        enAttente: (j['enAttente'] as num).toInt(),
        creditDisponible: (j['creditDisponible'] as num).toInt(),
        prochaineEcheance:
            j['prochaineEcheance'] == null ? null : DateTime.parse(j['prochaineEcheance'] as String).toLocal(),
        montantProchaineEcheance: (j['montantProchaineEcheance'] as num? ?? 0).toInt(),
        retenueAutomatiqueActive: (j['retenueAutomatiqueActive'] ?? false) as bool,
        soldeYango: (j['soldeYango'] as num?)?.toInt(),
        points: (j['points'] as num? ?? 0).toInt(),
        motifsBlocage: ((j['motifsBlocage'] ?? const []) as List).cast<String>(),
      );
}
