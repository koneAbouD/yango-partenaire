/// Identité actuelle d'un chauffeur, pour préremplir le formulaire de modification (ADR 0026). Le téléphone et le
/// permis ne sont pas toujours connus en clair : [telephone] `null` affiche [telephoneMasque] en indication.
class IdentiteModifiable {
  const IdentiteModifiable({
    this.prenom,
    this.nom,
    this.telephone,
    this.telephoneMasque,
    this.permisDelivreLe,
    this.permisExpireLe,
    this.dateNaissance,
  });

  final String? prenom;
  final String? nom;
  final String? telephone;
  final String? telephoneMasque;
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
