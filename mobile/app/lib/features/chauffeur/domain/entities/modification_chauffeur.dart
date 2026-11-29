/// Identité actuelle d'un chauffeur, pour préremplir le formulaire de modification (ADR 0026). Le téléphone et le
/// permis ne sont pas toujours connus en clair : [telephone] `null` affiche [telephoneMasque] en indication.
class IdentiteModifiable {
  const IdentiteModifiable({
    this.prenom,
    this.nom,
    this.telephone,
    this.telephoneMasque,
    this.numeroPermis,
    this.permisDelivreLe,
    this.permisExpireLe,
    this.dateNaissance,
  });

  final String? prenom;
  final String? nom;
  final String? telephone;
  final String? telephoneMasque;

  /// Numéro du permis en clair, s'il a pu être lu (lecture tracée) ; `null` : champ vide, « inchangé ».
  final String? numeroPermis;
  final DateTime? permisDelivreLe;
  final DateTime? permisExpireLe;
  final DateTime? dateNaissance;
}

/// Modification envoyée au serveur : seuls les champs renseignés changent, les autres restent tels quels.
class ModificationChauffeur {
  const ModificationChauffeur({
    this.prenom,
    this.nom,
    this.telephone,
    this.numeroPermis,
    this.permisDelivreLe,
    this.permisExpireLe,
    this.dateNaissance,
  });

  final String? prenom;
  final String? nom;
  final String? telephone;
  final String? numeroPermis;
  final DateTime? permisDelivreLe;
  final DateTime? permisExpireLe;
  final DateTime? dateNaissance;

  bool get vide => versApi().isEmpty;

  static String _jour(DateTime d) => d.toIso8601String().substring(0, 10);

  Map<String, dynamic> versApi() => {
        'prenom': ?prenom,
        'nom': ?nom,
        'telephone': ?telephone,
        'numeroPermis': ?numeroPermis,
        'permisDelivreLe': ?(permisDelivreLe == null ? null : _jour(permisDelivreLe!)),
        'permisExpireLe': ?(permisExpireLe == null ? null : _jour(permisExpireLe!)),
        'dateNaissance': ?(dateNaissance == null ? null : _jour(dateNaissance!)),
      };
}

/// Identité d'un chauffeur du parc lue chez Yango (permis, dates), pour préremplir sa modification (ADR 0032).
class IdentiteChauffeur {
  const IdentiteChauffeur({
    this.prenom,
    this.nom,
    this.telephone,
    this.numeroPermis,
    this.permisPays,
    this.permisDelivreLe,
    this.permisExpireLe,
    this.dateNaissance,
    this.conduitDepuis,
  });

  factory IdentiteChauffeur.fromJson(Map<String, dynamic> j) {
    DateTime? jour(Object? v) => v is String ? DateTime.tryParse(v) : null;
    return IdentiteChauffeur(
      prenom: j['prenom'] as String?,
      nom: j['nom'] as String?,
      telephone: j['telephone'] as String?,
      numeroPermis: j['numeroPermis'] as String?,
      permisPays: j['permisPays'] as String?,
      permisDelivreLe: jour(j['permisDelivreLe']),
      permisExpireLe: jour(j['permisExpireLe']),
      dateNaissance: jour(j['dateNaissance']),
      conduitDepuis: jour(j['conduitDepuis']),
    );
  }

  final String? prenom;
  final String? nom;
  final String? telephone;
  final String? numeroPermis;
  final String? permisPays;
  final DateTime? permisDelivreLe;
  final DateTime? permisExpireLe;
  final DateTime? dateNaissance;
  final DateTime? conduitDepuis;
}
