import 'statut_inscription.dart';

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
    this.documents = const [],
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
  final List<DocumentInscription> documents;

  String get nomComplet => '$prenom $nom';

  bool get documentsComplets =>
      TypeDocument.obligatoires.every((t) => documents.any((d) => d.type == t));
}

class Identite {
  const Identite({required this.telephone, required this.numeroPermis, required this.numeroPiece});

  final String telephone;
  final String numeroPermis;
  final String numeroPiece;
}
