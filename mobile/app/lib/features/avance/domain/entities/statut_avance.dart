enum StatutAvance {
  demandee('DEMANDEE', 'En attente de validation'),
  validee('VALIDEE', 'Validée'),
  rechargeEnCours('RECHARGE_EN_COURS', 'Recharge en cours'),
  enCours('EN_COURS', 'À rembourser'),
  partiellementRemboursee('PARTIELLEMENT_REMBOURSEE', 'Partiellement remboursée'),
  soldee('SOLDEE', 'Soldée'),
  refusee('REFUSEE', 'Refusée'),
  echecRecharge('ECHEC_RECHARGE', 'Recharge échouée'),
  enRetard('EN_RETARD', 'En retard'),
  contentieux('CONTENTIEUX', 'Contentieux'),
  annulee('ANNULEE', 'Annulée');

  const StatutAvance(this.code, this.libelle);

  final String code;
  final String libelle;

  static StatutAvance depuis(String code) => values.firstWhere((s) => s.code == code);

  bool get ouverte => const {enCours, partiellementRemboursee, enRetard, contentieux}.contains(this);

  bool get rechargeEnAttente => this == validee || this == rechargeEnCours;
}
