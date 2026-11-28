import '../../domain/entities/gains.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/entities/statut_inscription.dart';
import '../../domain/entities/vehicule_apporte.dart';

DateTime _date(Object v) => DateTime.parse(v as String).toLocal();

/// Date sans heure (« 2020-01-15 ») : lue telle quelle, sans conversion de fuseau.
DateTime? _jour(Object? v) => v == null ? null : DateTime.parse(v as String);

class InscriptionModel extends Inscription {
  const InscriptionModel({
    required super.id,
    required super.statut,
    required super.prenom,
    required super.nom,
    required super.telephoneMasque,
    required super.soumiseLe,
    super.signauxFraude,
    super.motif,
    super.erreurYango,
    super.chauffeurId,
    super.vehicule,
    super.vehiculeYangoCarId,
    super.vehiculeErreur,
    super.documents,
    super.permisDelivreLe,
    super.permisExpireLe,
    super.dateNaissance,
  });

  factory InscriptionModel.fromJson(Map<String, dynamic> j) => InscriptionModel(
        id: j['id'] as String,
        statut: StatutInscription.depuis(j['statut'] as String),
        prenom: j['prenom'] as String,
        nom: j['nom'] as String,
        telephoneMasque: (j['telephoneMasque'] ?? '') as String,
        soumiseLe: _date(j['soumiseLe']),
        signauxFraude: ((j['signauxFraude'] ?? const []) as List).cast<String>(),
        motif: j['motif'] as String?,
        erreurYango: j['erreurYango'] as String?,
        chauffeurId: j['chauffeurId'] as String?,
        permisDelivreLe: _jour(j['permisDelivreLe']),
        permisExpireLe: _jour(j['permisExpireLe']),
        dateNaissance: _jour(j['dateNaissance']),
        vehicule: j['vehicule'] == null ? null : VehiculeApporte.fromJson(j['vehicule'] as Map<String, dynamic>),
        vehiculeYangoCarId: (j['vehicule'] as Map<String, dynamic>?)?['yangoCarId'] as String?,
        vehiculeErreur: (j['vehicule'] as Map<String, dynamic>?)?['erreur'] as String?,
        documents: ((j['documents'] ?? const []) as List)
            .map((d) => d as Map<String, dynamic>)
            .map((d) => DocumentInscription(
                id: d['id'] as String, type: TypeDocument.depuis(d['type'] as String), prisLe: _date(d['prisLe'])))
            .toList(),
      );

  static List<Inscription> liste(dynamic data) =>
      (data as List).map((e) => InscriptionModel.fromJson(e as Map<String, dynamic>)).toList();
}

class ReleveModel extends Releve {
  const ReleveModel({
    required super.id,
    required super.prospecteurId,
    required super.mois,
    required super.total,
    required super.statut,
    super.lignes,
  });

  factory ReleveModel.fromJson(Map<String, dynamic> j) => ReleveModel(
        id: j['id'] as String,
        prospecteurId: j['prospecteurId'] as String,
        mois: j['mois'] as String,
        total: (j['total'] as num).toInt(),
        statut: j['statut'] as String,
        lignes: ((j['lignes'] ?? const []) as List)
            .map((l) => l as Map<String, dynamic>)
            .map((l) => LigneCommission(
                type: l['type'] as String, montant: (l['montant'] as num).toInt(), detail: l['detail'] as String?))
            .toList(),
      );

  static List<Releve> liste(dynamic data) =>
      (data as List).map((e) => ReleveModel.fromJson(e as Map<String, dynamic>)).toList();
}

class GainsModel extends Gains {
  const GainsModel({
    required super.inscrits,
    required super.enValidation,
    required super.crees,
    required super.actives,
    required super.retenus,
    required super.activationsDuMois,
    required super.majorationPalier,
    required super.estimationDuMois,
    super.prochainPalierA,
    super.releves,
    super.pipeline,
  });

  factory GainsModel.fromJson(Map<String, dynamic> j) => GainsModel(
        inscrits: (j['inscrits'] as num).toInt(),
        enValidation: (j['enValidation'] as num).toInt(),
        crees: (j['crees'] as num).toInt(),
        actives: (j['actives'] as num).toInt(),
        retenus: (j['retenus'] as num).toInt(),
        activationsDuMois: (j['activationsDuMois'] as num).toInt(),
        majorationPalier: (j['majorationPalier'] as num? ?? 0).toDouble(),
        estimationDuMois: (j['estimationDuMois'] as num).toInt(),
        prochainPalierA: (j['prochainPalierA'] as num?)?.toInt(),
        releves: ReleveModel.liste(j['releves'] ?? const []),
        pipeline: ((j['pipeline'] ?? const []) as List)
            .map((p) => p as Map<String, dynamic>)
            .map((p) => Progression(
                  inscription: InscriptionModel.fromJson(p['inscription'] as Map<String, dynamic>),
                  coursesActivation: (p['coursesFenetreActivation'] as num).toInt(),
                  seuilActivation: (p['seuilActivation'] as num).toInt(),
                  coursesRetention: (p['coursesFenetreRetention'] as num).toInt(),
                  seuilRetention: (p['seuilRetention'] as num).toInt(),
                  active: p['active'] as bool,
                  retenu: p['retenu'] as bool,
                ))
            .toList(),
      );
}

Prospecteur prospecteurDepuis(Map<String, dynamic> j) => Prospecteur(
    id: j['id'] as String,
    nom: j['nom'] as String,
    telephone: j['telephone'] as String,
    statut: j['statut'] as String,
    type: j['type'] as String,
    creationDirecte: (j['creationDirecte'] ?? false) as bool);
