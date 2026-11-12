class Remboursement {
  const Remboursement({
    required this.id,
    required this.chauffeurId,
    required this.montant,
    required this.canal,
    required this.date,
    this.reference,
  });

  final String id;
  final String chauffeurId;
  final int montant;
  final String canal;
  final DateTime date;
  final String? reference;

  String get libelleCanal => switch (canal) {
        'ESPECES' => 'Espèces',
        'RETENUE_YANGO' => 'Retenue sur solde Yango',
        'WAVE' => 'Wave',
        'ORANGE' => 'Orange Money',
        'MTN' => 'MTN MoMo',
        'MOOV' => 'Moov Money',
        _ => canal,
      };
}
