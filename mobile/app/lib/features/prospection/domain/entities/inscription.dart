import 'statut_inscription.dart';
import 'vehicule_apporte.dart';

class DocumentInscription {
  const DocumentInscription({required this.id, required this.type, required this.prisLe});

  final String id;
  final TypeDocument type;
  final DateTime prisLe;
}

/// Dossier d'inscription vu du serveur (téléphone masqué, données personnelles chiffrées).
class Inscription {
  const Inscription({
    required this.id,
    required this.statut,
    required this.prenom,
    required this.nom,
    required this.telephoneMasque,
    required this.soumiseLe,
    this.signauxFraude = const [],
    this.motif,
    this.erreurYango,
    this.chauffeurId,
    this.vehicule,
    this.vehiculeYangoCarId,
    this.vehiculeErreur,
    this.documents = const [],
    this.permisDelivreLe,
    this.permisExpireLe,
    this.dateNaissance,
  });

  final String id;
  final StatutInscription statut;
  final String prenom;
  final String nom;
  final String telephoneMasque;
  final DateTime soumiseLe;
  final List<String> signauxFraude;
  final String? motif;
  final String? erreurYango;
  final String? chauffeurId;
  final VehiculeApporte? vehicule;

  /// Véhicule créé et lié chez Yango.
  final String? vehiculeYangoCarId;

  /// Motif du refus de Yango pour le véhicule (le profil du chauffeur, lui, est créé).
  final String? vehiculeErreur;
  final List<DocumentInscription> documents;
  final DateTime? permisDelivreLe;
  final DateTime? permisExpireLe;
  final DateTime? dateNaissance;

  String get nomComplet => '$prenom $nom';

  bool get documentsComplets =>
      TypeDocument.obligatoires.every((t) => documents.any((d) => d.type == t));
}

class Identite {
  const Identite({required this.telephone, required this.numeroPermis, this.numeroPiece});

  final String telephone;
  final String numeroPermis;
  final String? numeroPiece;
}
