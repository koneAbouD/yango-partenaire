/// Couleurs proposées pour un véhicule : la liste fermée de la Fleet API (ADR 0019).
enum CouleurVehicule {
  blanc('BLANC', 'Blanc'),
  noir('NOIR', 'Noir'),
  gris('GRIS', 'Gris'),
  beige('BEIGE', 'Beige'),
  jaune('JAUNE', 'Jaune'),
  orange('ORANGE', 'Orange'),
  rouge('ROUGE', 'Rouge'),
  rose('ROSE', 'Rose'),
  violet('VIOLET', 'Violet'),
  bleu('BLEU', 'Bleu'),
  bleuClair('BLEU_CLAIR', 'Bleu clair'),
  vert('VERT', 'Vert'),
  marron('MARRON', 'Marron');

  const CouleurVehicule(this.code, this.libelle);

  final String code;
  final String libelle;

  static CouleurVehicule depuis(String code) => values.firstWhere((c) => c.code == code);
}

enum BoiteVitesses {
  manuelle('MANUELLE', 'Manuelle'),
  automatique('AUTOMATIQUE', 'Automatique');

  const BoiteVitesses(this.code, this.libelle);

  final String code;
  final String libelle;

  static BoiteVitesses depuis(String code) => values.firstWhere((b) => b.code == code);
}

/// Véhicule apporté par le chauffeur, saisi dans son dossier (étape facultative) : créé dans le parc Yango puis lié
/// au chauffeur, une fois son profil créé.
class VehiculeApporte {
  const VehiculeApporte({
    required this.marque,
    required this.modele,
    required this.annee,
    required this.couleur,
    required this.immatriculation,
    required this.boite,
  });

  factory VehiculeApporte.fromJson(Map<String, dynamic> j) => VehiculeApporte(
    marque: j['marque'] as String,
    modele: j['modele'] as String,
    annee: (j['annee'] as num).toInt(),
    couleur: CouleurVehicule.depuis(j['couleur'] as String),
    immatriculation: j['immatriculation'] as String,
    boite: BoiteVitesses.depuis(j['boite'] as String),
  );

  final String marque;
  final String modele;
  final int annee;
  final CouleurVehicule couleur;
  final String immatriculation;
  final BoiteVitesses boite;

  String get libelle => '$marque $modele';

  Map<String, dynamic> toJson() => {
    'marque': marque,
    'modele': modele,
    'annee': annee,
    'couleur': couleur.code,
    'immatriculation': immatriculation,
    'boite': boite.code,
  };
}
