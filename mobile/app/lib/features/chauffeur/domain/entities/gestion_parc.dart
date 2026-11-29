import '../../../prospection/domain/entities/vehicule_apporte.dart';

/// Chauffeur saisi par la gestion depuis le back-office (dossier validé d'office, ADR 0023). [id] est tiré à la
/// saisie : un renvoi ne crée pas de doublon.
class NouveauChauffeur {
  const NouveauChauffeur({
    required this.id,
    required this.prenom,
    required this.nom,
    required this.telephone,
    required this.numeroPermis,
    required this.permisDelivreLe,
    required this.permisExpireLe,
    this.dateNaissance,
    this.vehicule,
  });

  final String id;
  final String prenom;
  final String nom;
  final String telephone;
  final String numeroPermis;
  final DateTime permisDelivreLe;
  final DateTime permisExpireLe;
  final DateTime? dateNaissance;
  final VehiculeApporte? vehicule;

  static String _jour(DateTime d) => d.toIso8601String().substring(0, 10);

  Map<String, dynamic> versApi() => {
        'id': id,
        'prenom': prenom,
        'nom': nom,
        'telephone': telephone,
        'numeroPermis': numeroPermis,
        'permisPays': 'civ',
        'permisDelivreLe': _jour(permisDelivreLe),
        'permisExpireLe': _jour(permisExpireLe),
        'dateNaissance': ?(dateNaissance == null ? null : _jour(dateNaissance!)),
        'saisieLe': DateTime.now().toUtc().toIso8601String(),
        'vehicule': ?vehicule?.toJson(),
      };
}

/// Véhicule de la copie locale du parc Yango, avec les chauffeurs qui y sont liés.
class VehiculeParc {
  const VehiculeParc({
    required this.yangoCarId,
    required this.immatriculation,
    this.marque,
    this.modele,
    this.annee,
    this.couleur,
    this.statut,
    this.conducteurs = const [],
  });

  factory VehiculeParc.fromJson(Map<String, dynamic> j) => VehiculeParc(
        yangoCarId: j['yangoCarId'] as String,
        immatriculation: (j['immatriculation'] ?? '') as String,
        marque: j['marque'] as String?,
        modele: j['modele'] as String?,
        annee: (j['annee'] as num?)?.toInt(),
        couleur: j['couleur'] as String?,
        statut: j['statut'] as String?,
        conducteurs: ((j['conducteurs'] ?? const []) as List).cast<String>(),
      );

  final String yangoCarId;
  final String immatriculation;
  final String? marque;
  final String? modele;
  final int? annee;

  /// Telle que Yango la donne (libellé russe) ou code de l'application (`BLANC`).
  final String? couleur;
  final String? statut;
  final List<String> conducteurs;

  String get libelle => [marque, modele].whereType<String>().join(' ').trim();

  static const _couleurs = {
    'Белый': 'Blanc', 'Черный': 'Noir', 'Серый': 'Gris', 'Бежевый': 'Beige', 'Желтый': 'Jaune',
    'Оранжевый': 'Orange', 'Красный': 'Rouge', 'Розовый': 'Rose', 'Фиолетовый': 'Violet', 'Синий': 'Bleu',
    'Голубой': 'Bleu clair', 'Зеленый': 'Vert', 'Коричневый': 'Marron',
  };

  String? get couleurLibelle {
    final c = couleur;
    if (c == null) return null;
    return _couleurs[c] ?? CouleurVehicule.values.where((v) => v.code == c).firstOrNull?.libelle ?? c;
  }
}

/// Statuts d'un véhicule chez Yango (`park_profile.status`) et leur libellé.
const statutsVehicule = {
  'working': 'En service',
  'not_working': 'À l\'arrêt',
  'repairing': 'En réparation',
  'no_driver': 'Sans chauffeur',
  'pending': 'En traitement',
};

/// Statuts que la gestion peut donner à un véhicule (ADR 0031).
const statutsVehiculeModifiables = ['working', 'not_working', 'repairing'];

/// Fiche d'un véhicule du parc, lue chez Yango (ADR 0031).
class FicheVehicule {
  const FicheVehicule({
    required this.yangoCarId,
    required this.immatriculation,
    this.marque,
    this.modele,
    this.annee,
    this.couleur,
    this.couleurYango,
    this.boite,
    this.statut,
    this.indicatif,
    this.conducteurs = const [],
    this.aJour = true,
  });

  factory FicheVehicule.fromJson(Map<String, dynamic> j) => FicheVehicule(
        yangoCarId: j['yangoCarId'] as String,
        immatriculation: (j['immatriculation'] ?? '') as String,
        marque: j['marque'] as String?,
        modele: j['modele'] as String?,
        annee: (j['annee'] as num?)?.toInt(),
        couleur: CouleurVehicule.values.where((c) => c.code == j['couleur']).firstOrNull,
        couleurYango: j['couleurYango'] as String?,
        boite: BoiteVitesses.values.where((b) => b.code == j['boite']).firstOrNull,
        statut: j['statut'] as String?,
        indicatif: j['indicatif'] as String?,
        conducteurs: ((j['conducteurs'] ?? const []) as List).cast<String>(),
        aJour: (j['aJour'] ?? true) as bool,
      );

  final String yangoCarId;
  final String immatriculation;
  final String? marque;
  final String? modele;
  final int? annee;

  /// `null` si Yango donne une couleur hors de la liste fermée ; [couleurYango] garde alors son libellé.
  final CouleurVehicule? couleur;
  final String? couleurYango;
  final BoiteVitesses? boite;
  final String? statut;
  final String? indicatif;
  final List<String> conducteurs;

  /// `false` : Yango n'a pas répondu, fiche tirée de la copie locale du parc.
  final bool aJour;

  String get libelle => [marque, modele].whereType<String>().join(' ').trim();

  String? get couleurLibelle => couleur?.libelle ??
      (couleurYango == null
          ? null
          : VehiculeParc(yangoCarId: yangoCarId, immatriculation: immatriculation, couleur: couleurYango)
              .couleurLibelle);
}

/// Modification d'un véhicule : un champ `null` reste inchangé ; le serveur ignore les valeurs identiques.
class ModificationVehicule {
  const ModificationVehicule(
      {this.marque, this.modele, this.annee, this.couleur, this.immatriculation, this.boite, this.statut});

  final String? marque;
  final String? modele;
  final int? annee;
  final CouleurVehicule? couleur;
  final String? immatriculation;
  final BoiteVitesses? boite;
  final String? statut;

  Map<String, dynamic> versApi() => {
        'marque': ?marque,
        'modele': ?modele,
        'annee': ?annee,
        'couleur': ?couleur?.code,
        'immatriculation': ?immatriculation,
        'boite': ?boite?.code,
        'statut': ?statut,
      };
}
