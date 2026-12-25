import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Date de la dernière notification vue sur ce téléphone, par compte : ce qui est arrivé depuis est signalé comme
/// nouveau. Simple repère de lecture : un stockage indisponible n'empêche jamais d'afficher les notifications.
class NotificationsVuesLocalDatasource {
  const NotificationsVuesLocalDatasource([this._stockage = const FlutterSecureStorage()]);

  final FlutterSecureStorage _stockage;

  static String _cle(String compte) => 'notifications.derniere_vue.$compte';

  /// `null` à la première ouverture de la page sur ce téléphone.
  Future<DateTime?> lire(String compte) async {
    try {
      return DateTime.tryParse(await _stockage.read(key: _cle(compte)) ?? '');
    } on Exception {
      return null;
    }
  }

  Future<void> enregistrer(String compte, DateTime date) async {
    try {
      await _stockage.write(key: _cle(compte), value: date.toUtc().toIso8601String());
    } on Exception {
      // Au pire, les mêmes notifications seront encore signalées à la prochaine ouverture.
    }
  }
}
