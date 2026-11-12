/// Notification push du chauffeur ou alerte du back-office.
class NotificationPartenaire {
  const NotificationPartenaire({
    required this.id,
    required this.canal,
    required this.gabarit,
    required this.titre,
    required this.contenu,
    required this.statut,
    required this.creeLe,
    this.reference,
  });

  final String id;
  final String canal;
  final String gabarit;
  final String titre;
  final String contenu;
  final String statut;
  final DateTime creeLe;
  final String? reference;
}
