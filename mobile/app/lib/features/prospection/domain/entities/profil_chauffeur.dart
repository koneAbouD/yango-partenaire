import 'etape_inscription.dart';
import 'inscription.dart';
import 'vehicule_apporte.dart';

/// Demande de nouveau véhicule d'un prospecteur non autorisé à créer sans validation (ADR 0025).
class DemandeVehicule {
  const DemandeVehicule({
    required this.id,
    this.inscriptionId,
    required this.immatriculation,
    required this.marque,
    required this.modele,
    required this.annee,
    required this.couleur,
    required this.statut,
    required this.creeLe,
    this.motif,
    this.chauffeur,
    this.prospecteur,
    this.decideLe,
  });

  factory DemandeVehicule.fromJson(Map<String, dynamic> j) => DemandeVehicule(
        id: j['id'] as String,
        inscriptionId: j['inscriptionId'] as String?,
        immatriculation: j['immatriculation'] as String,
        marque: j['marque'] as String,
        modele: j['modele'] as String,
        annee: (j['annee'] as num).toInt(),
        couleur: CouleurVehicule.values.where((c) => c.code == j['couleur']).firstOrNull,
        statut: j['statut'] as String,
        creeLe: DateTime.parse(j['creeLe'] as String).toLocal(),
        motif: j['motif'] as String?,
        chauffeur: j['chauffeur'] as String?,
        prospecteur: j['prospecteur'] as String?,
        decideLe: j['decideLe'] == null ? null : DateTime.parse(j['decideLe'] as String).toLocal(),
      );

  final String id;

  /// Dossier du chauffeur concerné.
  final String? inscriptionId;
  final String immatriculation;
  final String marque;
  final String modele;
  final int annee;
  final CouleurVehicule? couleur;

  /// `EN_ATTENTE`, `ACCEPTEE` ou `REFUSEE`.
  final String statut;
  final DateTime creeLe;
  final String? motif;
  final String? chauffeur;
  final String? prospecteur;

  /// Date de l'acceptation ou du refus.
  final DateTime? decideLe;

  bool get enAttente => statut == 'EN_ATTENTE';

  StatutDemandeVehicule? get etat => StatutDemandeVehicule.values.where((s) => s.code == statut).firstOrNull;
  String get libelle => '$marque $modele';
}

/// Véhicule actuel d'un chauffeur, tel que le prospecteur le voit.
class VehiculeActuel {
  const VehiculeActuel({required this.immatriculation, this.marque, this.modele});

  final String immatriculation;
  final String? marque;
  final String? modele;

  String get libelle => [marque, modele].whereType<String>().join(' ').trim();
}

/// Chauffeur inscrit par le prospecteur (ADR 0024) : son dossier, puis, une fois le profil créé chez Yango, son
/// niveau, son statut et son véhicule.
class ProfilChauffeur {
  const ProfilChauffeur({
    required this.inscription,
    required this.profilCree,
    this.niveau,
    this.workStatusYango,
    this.vehicule,
    this.demande,
    this.modifiable = false,
    this.modifiableJusqua,
    this.delaiModificationMinutes,
  });

  final Inscription inscription;
  final bool profilCree;
  final String? niveau;
  final String? workStatusYango;
  final VehiculeActuel? vehicule;

  /// Dernière demande de nouveau véhicule, s'il y en a une.
  final DemandeVehicule? demande;

  /// Le prospecteur peut corriger le chauffeur maintenant (ADR 0026).
  final bool modifiable;

  /// Fin de son délai, qui court depuis la création chez Yango ; `null` avant la création ou une fois passé.
  final DateTime? modifiableJusqua;

  /// Durée de ce délai, en minutes.
  final int? delaiModificationMinutes;
}
