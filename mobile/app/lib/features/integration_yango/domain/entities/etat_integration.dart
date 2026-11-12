class EtatSynchronisation {
  const EtatSynchronisation({required this.flux, this.dernierSucces, this.derniereErreur, this.derniereErreurLe});

  final String flux;
  final DateTime? dernierSucces;
  final String? derniereErreur;
  final DateTime? derniereErreurLe;

  /// La dernière tentative a échoué (erreur postérieure au dernier succès).
  bool get enErreur =>
      derniereErreur != null && (dernierSucces == null || (derniereErreurLe?.isAfter(dernierSucces!) ?? false));
}

class OperationYango {
  const OperationYango({
    required this.id,
    required this.type,
    required this.statut,
    required this.creeLe,
    required this.alerteEmise,
    this.montant,
    this.derniereErreur,
  });

  final String id;
  final String type;
  final String statut;
  final DateTime creeLe;
  final bool alerteEmise;
  final int? montant;
  final String? derniereErreur;

  bool get relancable => statut == 'ECHEC';
}

class EtatIntegration {
  const EtatIntegration({required this.flux, required this.operations});

  final List<EtatSynchronisation> flux;
  final List<OperationYango> operations;
}
