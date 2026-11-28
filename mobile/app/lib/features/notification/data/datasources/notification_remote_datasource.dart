import '../../../../core/network/api_client.dart';
import '../models/notification_model.dart';

class NotificationRemoteDatasource {
  const NotificationRemoteDatasource(this._client);

  final ApiClient _client;

  Future<List<NotificationModel>> mesNotifications() async => NotificationModel.liste(await _client.get('/notifications'));

  Future<void> enregistrerAppareil(String jetonPush, String plateforme) =>
      _client.post('/notifications/appareils', {'jetonPush': jetonPush, 'plateforme': plateforme});

  Future<void> supprimerAppareil(String jetonPush) =>
      _client.delete('/notifications/appareils/${Uri.encodeComponent(jetonPush)}');

  Future<List<NotificationModel>> alertes() async => NotificationModel.liste(await _client.get('/alertes'));

  Future<void> marquerLue(String id) => _client.post('/alertes/$id/lue');
}
