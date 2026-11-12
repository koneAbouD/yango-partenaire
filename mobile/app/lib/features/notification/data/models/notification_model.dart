import '../../domain/entities/notification.dart';

class NotificationModel extends NotificationPartenaire {
  const NotificationModel({
    required super.id,
    required super.canal,
    required super.gabarit,
    required super.titre,
    required super.contenu,
    required super.statut,
    required super.creeLe,
    super.reference,
  });

  factory NotificationModel.fromJson(Map<String, dynamic> j) => NotificationModel(
        id: j['id'] as String,
        canal: j['canal'] as String,
        gabarit: j['gabarit'] as String,
        titre: j['titre'] as String,
        contenu: j['contenu'] as String,
        statut: j['statut'] as String,
        creeLe: DateTime.parse(j['creeLe'] as String).toLocal(),
        reference: j['reference'] as String?,
      );

  static List<NotificationModel> liste(dynamic data) =>
      (data as List).map((e) => NotificationModel.fromJson(e as Map<String, dynamic>)).toList();
}
