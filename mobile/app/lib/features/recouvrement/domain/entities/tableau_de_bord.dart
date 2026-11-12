class Debiteur {
  const Debiteur({required this.chauffeurId, required this.nom, required this.encours});

  final String chauffeurId;
  final String nom;
  final int encours;
}

/// Indicateurs du recouvrement (section 4.6). Les taux sont en pourcentage.
class TableauDeBord {
  const TableauDeBord({
    required this.encoursTotal,
    required this.retard1a3,
    required this.retard4a15,
    required this.retard16a30,
    required this.retardPlus30,
    required this.topDebiteurs,
    required this.rechargesEnEchec30j,
    required this.avancesAValider,
    this.tauxRecouvrement7j,
    this.tauxRecouvrement30j,
    this.partRetenue30j,
    this.delaiMoyenHeures,
  });

  final int encoursTotal;
  final int retard1a3;
  final int retard4a15;
  final int retard16a30;
  final int retardPlus30;
  final List<Debiteur> topDebiteurs;
  final int rechargesEnEchec30j;
  final int avancesAValider;
  final double? tauxRecouvrement7j;
  final double? tauxRecouvrement30j;
  final double? partRetenue30j;
  final double? delaiMoyenHeures;

  int get encoursEnRetard => retard1a3 + retard4a15 + retard16a30 + retardPlus30;
}
