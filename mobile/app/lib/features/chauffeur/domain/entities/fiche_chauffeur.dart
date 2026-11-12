class FicheChauffeur {
  const FicheChauffeur({
    required this.id,
    required this.statut,
    required this.niveau,
    required this.retenueAutorisee,
    this.yangoDriverId,
    this.prenom,
    this.nom,
    this.telephone,
    this.workStatusYango,
    this.plafondPersonnalise,
    this.soldeYango,
  });

  final String id;
  final String statut;
  final String niveau;
  final bool retenueAutorisee;
  final String? yangoDriverId;
  final String? prenom;
  final String? nom;
  final String? telephone;
  final String? workStatusYango;
  final int? plafondPersonnalise;
  final int? soldeYango;

  String get nomComplet => [prenom, nom].whereType<String>().join(' ').trim();
}
