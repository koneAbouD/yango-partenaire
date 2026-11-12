enum StatutInscription {
  soumise('SOUMISE', 'En attente de validation'),
  validee('VALIDEE', 'Validé'),
  creationEnCours('CREATION_EN_COURS', 'Création chez Yango'),
  creee('CREEE', 'Chauffeur créé'),
  rejetee('REJETEE', 'Rejeté'),
  rejeteeDoublon('REJETEE_DOUBLON', 'Doublon'),
  echecCreation('ECHEC_CREATION', 'Création échouée'),
  fraude('FRAUDE', 'Fraude');

  const StatutInscription(this.code, this.libelle);

  final String code;
  final String libelle;

  static StatutInscription depuis(String code) => values.firstWhere((s) => s.code == code);
}

enum TypeDocument {
  permis('PERMIS', 'Permis de conduire'),
  pieceIdentite('PIECE_IDENTITE', 'Pièce d\'identité'),
  photoChauffeur('PHOTO_CHAUFFEUR', 'Photo du chauffeur'),
  vehicule('VEHICULE', 'Véhicule');

  const TypeDocument(this.code, this.libelle);

  final String code;
  final String libelle;

  static const obligatoires = [permis, pieceIdentite, photoChauffeur];

  static TypeDocument depuis(String code) => values.firstWhere((t) => t.code == code);
}
