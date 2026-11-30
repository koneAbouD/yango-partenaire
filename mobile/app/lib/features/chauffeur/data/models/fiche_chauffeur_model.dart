import '../../domain/entities/fiche_chauffeur.dart';

class FicheChauffeurModel extends FicheChauffeur {
  const FicheChauffeurModel({
    required super.id,
    required super.statut,
    required super.niveau,
    required super.retenueAutorisee,
    super.yangoDriverId,
    super.prenom,
    super.nom,
    super.telephone,
    super.workStatusYango,
    super.currentStatusYango,
    super.plafondPersonnalise,
    super.soldeYango,
    super.limiteSoldeYango,
  });

  factory FicheChauffeurModel.fromJson(Map<String, dynamic> j) => FicheChauffeurModel(
        id: j['id'] as String,
        statut: j['statut'] as String,
        niveau: j['niveau'] as String,
        retenueAutorisee: (j['retenueAutorisee'] ?? false) as bool,
        yangoDriverId: j['yangoDriverId'] as String?,
        prenom: j['prenom'] as String?,
        nom: j['nom'] as String?,
        telephone: j['telephone'] as String?,
        workStatusYango: j['workStatusYango'] as String?,
        currentStatusYango: j['currentStatusYango'] as String?,
        plafondPersonnalise: (j['plafondPersonnalise'] as num?)?.toInt(),
        soldeYango: (j['soldeYango'] as num?)?.toInt(),
        limiteSoldeYango: (j['limiteSoldeYango'] as num?)?.toInt(),
      );
}
