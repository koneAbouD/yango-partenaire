class Echeance {
  const Echeance({
    required this.id,
    required this.rang,
    required this.montant,
    required this.montantRembourse,
    required this.dateEcheance,
    required this.statut,
  });

  final String id;
  final int rang;
  final int montant;
  final int montantRembourse;
  final DateTime dateEcheance;
  final String statut;

  int get restant => montant - montantRembourse;
}
