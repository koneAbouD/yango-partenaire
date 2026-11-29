import 'statut_inscription.dart';

/// Statut d'une demande de nouveau véhicule d'un prospecteur (ADR 0025).
enum StatutDemandeVehicule {
  enAttente('EN_ATTENTE', 'À valider'),
  acceptee('ACCEPTEE', 'Créé chez Yango'),
  refusee('REFUSEE', 'Refusé');

  const StatutDemandeVehicule(this.code, this.libelle);

  final String code;
  final String libelle;

  static StatutDemandeVehicule depuis(String code) => values.firstWhere((s) => s.code == code);
}

/// Étapes communes aux inscriptions de chauffeurs et de véhicules, pour un filtrage identique dans le back-office :
/// chaque étape regroupe les statuts propres à chaque type de demande.
enum EtapeInscription {
  aValider('À valider', 'À valider', 'Aucune demande à valider'),
  creees('Créés chez Yango', 'Créés chez Yango', 'Aucune création chez Yango'),
  echecs('Échecs et refus', 'Échecs et refus', 'Aucun échec ni refus'),
  toutes('Tous', 'Toutes les demandes', 'Aucune demande');

  const EtapeInscription(this.filtre, this.titre, this.vide);

  final String filtre;
  final String titre;
  final String vide;

  /// Statuts des dossiers de chauffeurs ; vide : tous.
  Set<StatutInscription> get statutsChauffeur => switch (this) {
    aValider => {StatutInscription.soumise},
    creees => {StatutInscription.creationEnCours, StatutInscription.creee},
    echecs => {
      StatutInscription.echecCreation,
      StatutInscription.rejetee,
      StatutInscription.rejeteeDoublon,
      StatutInscription.fraude,
    },
    toutes => const {},
  };

  /// Statuts des demandes de véhicules.
  Set<StatutDemandeVehicule> get statutsVehicule => switch (this) {
    aValider => {StatutDemandeVehicule.enAttente},
    creees => {StatutDemandeVehicule.acceptee},
    echecs => {StatutDemandeVehicule.refusee},
    toutes => StatutDemandeVehicule.values.toSet(),
  };
}
