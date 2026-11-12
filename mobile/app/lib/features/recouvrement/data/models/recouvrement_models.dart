import '../../../avance/domain/entities/statut_avance.dart';
import '../../domain/entities/dette_en_retard.dart';
import '../../domain/entities/tableau_de_bord.dart';

class DetteEnRetardModel extends DetteEnRetard {
  const DetteEnRetardModel({
    required super.avanceId,
    required super.chauffeurId,
    required super.nom,
    required super.statut,
    required super.restant,
    required super.plusAncienneEcheance,
    required super.joursRetard,
    required super.contentieuxPropose,
    super.telephone,
  });

  factory DetteEnRetardModel.fromJson(Map<String, dynamic> j) => DetteEnRetardModel(
        avanceId: j['avanceId'] as String,
        chauffeurId: j['chauffeurId'] as String,
        nom: (j['nom'] ?? '') as String,
        statut: StatutAvance.depuis(j['statut'] as String),
        restant: (j['restant'] as num).toInt(),
        plusAncienneEcheance: DateTime.parse(j['plusAncienneEcheance'] as String).toLocal(),
        joursRetard: (j['joursRetard'] as num).toInt(),
        contentieuxPropose: (j['contentieuxPropose'] ?? false) as bool,
        telephone: j['telephone'] as String?,
      );
}

class TableauDeBordModel extends TableauDeBord {
  const TableauDeBordModel({
    required super.encoursTotal,
    required super.retard1a3,
    required super.retard4a15,
    required super.retard16a30,
    required super.retardPlus30,
    required super.topDebiteurs,
    required super.rechargesEnEchec30j,
    required super.avancesAValider,
    super.tauxRecouvrement7j,
    super.tauxRecouvrement30j,
    super.partRetenue30j,
    super.delaiMoyenHeures,
  });

  factory TableauDeBordModel.fromJson(Map<String, dynamic> j) => TableauDeBordModel(
        encoursTotal: (j['encoursTotal'] as num).toInt(),
        retard1a3: (j['encoursRetard1a3'] as num).toInt(),
        retard4a15: (j['encoursRetard4a15'] as num).toInt(),
        retard16a30: (j['encoursRetard16a30'] as num).toInt(),
        retardPlus30: (j['encoursRetardPlus30'] as num).toInt(),
        topDebiteurs: ((j['topDebiteurs'] ?? const []) as List)
            .map((e) => e as Map<String, dynamic>)
            .map((d) => Debiteur(
                chauffeurId: d['chauffeurId'] as String, nom: (d['nom'] ?? '') as String,
                encours: (d['encours'] as num).toInt()))
            .toList(),
        rechargesEnEchec30j: (j['rechargesEnEchec30j'] as num).toInt(),
        avancesAValider: (j['avancesAValider'] as num).toInt(),
        tauxRecouvrement7j: (j['tauxRecouvrement7j'] as num?)?.toDouble(),
        tauxRecouvrement30j: (j['tauxRecouvrement30j'] as num?)?.toDouble(),
        partRetenue30j: (j['partRetenueAutomatique30j'] as num?)?.toDouble(),
        delaiMoyenHeures: (j['delaiMoyenRemboursementHeures'] as num?)?.toDouble(),
      );
}
