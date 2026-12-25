/// État d'une demande de changement de numéro (ADR 0037).
enum StatutDemandeNumero {
  enAttente('EN_ATTENTE'),
  enCours('EN_COURS'),
  acceptee('ACCEPTEE'),
  refusee('REFUSEE'),
  annulee('ANNULEE'),
  expiree('EXPIREE');

  const StatutDemandeNumero(this.code);

  final String code;

  static StatutDemandeNumero depuis(String code) =>
      values.firstWhere((s) => s.code == code, orElse: () => StatutDemandeNumero.expiree);
}

/// Dernière demande du chauffeur connecté ; le nouveau numéro n'en montre que la fin.
class DemandeNumero {
  const DemandeNumero({
    required this.statut,
    required this.nouveauTelephoneMasque,
    required this.creeLe,
    required this.expireLe,
    this.motif,
  });

  final StatutDemandeNumero statut;
  final String nouveauTelephoneMasque;
  final DateTime creeLe;
  final DateTime expireLe;

  /// Motif d'un refus.
  final String? motif;

  bool get ouverte => statut == StatutDemandeNumero.enAttente || statut == StatutDemandeNumero.enCours;

  /// Refus à annoncer : au-delà, il ne concerne plus le chauffeur (application réinstallée, autre téléphone).
  static const annonceRefus = Duration(days: 7);

  bool refusRecent(DateTime maintenant) =>
      statut == StatutDemandeNumero.refusee && maintenant.difference(creeLe) < annonceRefus;

  bool get annulable => statut == StatutDemandeNumero.enAttente;
}
