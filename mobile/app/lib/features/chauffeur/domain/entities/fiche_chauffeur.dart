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
    this.currentStatusYango,
    this.plafondPersonnalise,
    this.soldeYango,
    this.limiteSoldeYango,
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

  /// Présence chez Yango : `offline`, `free`, `busy`, `in_order_free`, `in_order_busy`.
  final String? currentStatusYango;
  final int? plafondPersonnalise;
  final int? soldeYango;

  /// Solde en dessous duquel Yango ne donne plus de commandes au chauffeur.
  final int? limiteSoldeYango;

  String get nomComplet => [prenom, nom].whereType<String>().join(' ').trim();
}
