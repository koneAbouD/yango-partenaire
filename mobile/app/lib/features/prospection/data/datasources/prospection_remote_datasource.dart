import '../../../../core/network/api_client.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/gains.dart';
import '../../domain/entities/inscription.dart';
import '../models/prospection_models.dart';

class ProspectionRemoteDatasource {
  const ProspectionRemoteDatasource(this._client);

  final ApiClient _client;

  Future<Inscription> inscrire(Brouillon b) async =>
      InscriptionModel.fromJson(await _client.post('/prospects', b.versApi()) as Map<String, dynamic>);

  Future<void> envoyerPhoto(String inscriptionId, PhotoBrouillon photo, List<int> octets) =>
      _client.postFichier('/prospects/$inscriptionId/documents',
          champs: {
            'type': photo.type.code,
            'latitude': '${photo.latitude}',
            'longitude': '${photo.longitude}',
            'prisLe': photo.prisLe.toUtc().toIso8601String(),
          },
          octets: octets,
          nomFichier: '${photo.type.code.toLowerCase()}.jpg',
          contentType: 'image/jpeg');

  Future<Gains> mesGains() async => GainsModel.fromJson(await _client.get('/prospecteurs/me/gains') as Map<String, dynamic>);

  Future<List<Releve>> mesReleves() async => ReleveModel.liste(await _client.get('/prospecteurs/me/releves'));

  Future<List<Inscription>> inscriptions(String? statut) async =>
      InscriptionModel.liste(await _client.get('/prospects', query: {'statut': ?statut}));

  Future<Inscription> inscription(String id) async =>
      InscriptionModel.fromJson(await _client.get('/prospects/$id') as Map<String, dynamic>);

  Future<Identite> identite(String id) async {
    final j = await _client.get('/prospects/$id/identite') as Map<String, dynamic>;
    return Identite(
        telephone: j['telephone'] as String, numeroPermis: j['numeroPermis'] as String, numeroPiece: j['numeroPiece'] as String);
  }

  Future<List<int>> photo(String inscriptionId, String documentId) =>
      _client.getOctets('/prospects/$inscriptionId/documents/$documentId');

  Future<Inscription> decider(String id, {required bool valider, String? motif}) async => InscriptionModel.fromJson(
      await _client.post('/prospects/$id/validation', {'decision': valider ? 'VALIDER' : 'REJETER', 'motif': ?motif})
          as Map<String, dynamic>);

  Future<Inscription> fraude(String id, String motif) async =>
      InscriptionModel.fromJson(await _client.post('/prospects/$id/fraude', {'motif': motif}) as Map<String, dynamic>);

  Future<List<Prospecteur>> prospecteurs() async =>
      ((await _client.get('/prospecteurs')) as List).map((e) => prospecteurDepuis(e as Map<String, dynamic>)).toList();

  Future<Prospecteur> creerProspecteur(String nom, String telephone, String type) async => prospecteurDepuis(
      await _client.post('/prospecteurs', {'nom': nom, 'telephone': telephone, 'type': type}) as Map<String, dynamic>);

  Future<List<Releve>> calculer(String mois) async =>
      ReleveModel.liste(await _client.post('/commissions/calcul', null, null, {'mois': mois}));

  Future<List<Releve>> releves(String mois) async =>
      ReleveModel.liste(await _client.get('/commissions/releves', query: {'mois': mois}));

  Future<Releve> validerReleve(String id) async =>
      ReleveModel.fromJson(await _client.post('/commissions/releves/$id/validation') as Map<String, dynamic>);

  Future<Releve> payerReleve(String id, String canal, String? reference) async => ReleveModel.fromJson(
      await _client.post('/commissions/releves/$id/paiement', {'canal': canal, 'reference': ?reference})
          as Map<String, dynamic>);
}
