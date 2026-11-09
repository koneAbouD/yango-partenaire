import 'dart:math';

import 'package:dio/dio.dart';

import 'erreur.dart';
import 'modeles.dart';

/// Accès typé à l'API. Le [Dio] fourni porte l'URL de base (`…/api/v1`) et le jeton.
class PartenaireApi {
  PartenaireApi(this._dio);

  final Dio _dio;

  /// Clé d'idempotence pour les POST d'argent : une relance réseau ne crée pas de doublon.
  static String nouvelleCle() {
    final alea = Random.secure();
    return List.generate(16, (_) => alea.nextInt(256).toRadixString(16).padLeft(2, '0')).join();
  }

  Future<T> _appel<T>(Future<Response<dynamic>> Function() requete, T Function(dynamic) lire) async {
    try {
      final reponse = await requete();
      return lire(reponse.data);
    } on DioException catch (e) {
      throw ErreurApi.depuis(e);
    }
  }

  List<T> _liste<T>(dynamic data, T Function(Map<String, dynamic>) lire) =>
      (data as List).map((e) => lire(e as Map<String, dynamic>)).toList();

  // ---------------------------------------------------------------- espace chauffeur

  Future<SituationChauffeur> maSituation() =>
      _appel(() => _dio.get('/chauffeurs/moi/situation'), (d) => SituationChauffeur.fromJson(d as Map<String, dynamic>));

  Future<Avance> demanderAvance(int montant, {required String cle}) => _appel(
        () => _dio.post('/avances', data: {'montant': montant}, options: Options(headers: {'Idempotency-Key': cle})),
        (d) => Avance.fromJson(d as Map<String, dynamic>),
      );

  Future<List<Avance>> mesAvances() => _appel(() => _dio.get('/avances/mes-avances'), (d) => _liste(d, Avance.fromJson));

  Future<Avance> avance(String id) =>
      _appel(() => _dio.get('/avances/$id'), (d) => Avance.fromJson(d as Map<String, dynamic>));

  Future<Historique> monHistorique() =>
      _appel(() => _dio.get('/chauffeurs/moi/historique'), (d) => Historique.fromJson(d as Map<String, dynamic>));

  Future<List<Notification>> mesNotifications() =>
      _appel(() => _dio.get('/notifications'), (d) => _liste(d, Notification.fromJson));

  Future<void> enregistrerAppareil(String jetonPush, String plateforme) => _appel(
        () => _dio.post('/notifications/appareils', data: {'jetonPush': jetonPush, 'plateforme': plateforme}),
        (_) {},
      );

  // ---------------------------------------------------------------- gestion (back-office)

  Future<List<Avance>> avances({String? statut, String? chauffeurId, int limite = 100}) => _appel(
        () => _dio.get('/avances', queryParameters: {
          'statut': ?statut,
          'chauffeurId': ?chauffeurId,
          'limite': limite,
        }),
        (d) => _liste(d, Avance.fromJson),
      );

  Future<Avance> demanderPour(String chauffeurId, int montant, {required String cle}) => _appel(
        () => _dio.post('/avances',
            data: {'chauffeurId': chauffeurId, 'montant': montant}, options: Options(headers: {'Idempotency-Key': cle})),
        (d) => Avance.fromJson(d as Map<String, dynamic>),
      );

  Future<Avance> valider(String avanceId) => _appel(
        () => _dio.post('/avances/$avanceId/validation', data: {'decision': 'VALIDER'}),
        (d) => Avance.fromJson(d as Map<String, dynamic>),
      );

  Future<Avance> refuser(String avanceId, String motif) => _appel(
        () => _dio.post('/avances/$avanceId/validation', data: {'decision': 'REFUSER', 'motif': motif}),
        (d) => Avance.fromJson(d as Map<String, dynamic>),
      );

  Future<Avance> annuler(String avanceId, String motif) => _appel(
        () => _dio.post('/avances/$avanceId/annulation', data: {'motif': motif}),
        (d) => Avance.fromJson(d as Map<String, dynamic>),
      );

  Future<Avance> passerEnContentieux(String avanceId, String motif) => _appel(
        () => _dio.post('/avances/$avanceId/contentieux', data: {'motif': motif}),
        (d) => Avance.fromJson(d as Map<String, dynamic>),
      );

  Future<Remboursement> encaisserEspeces(String chauffeurId, int montant,
          {String? reference, required String cle}) =>
      _appel(
        () => _dio.post('/remboursements',
            data: {'chauffeurId': chauffeurId, 'montant': montant, 'reference': ?reference},
            options: Options(headers: {'Idempotency-Key': cle})),
        (d) => Remboursement.fromJson(d as Map<String, dynamic>),
      );

  Future<List<FicheChauffeur>> chauffeurs({String? recherche, int limite = 50}) => _appel(
        () => _dio.get('/chauffeurs', queryParameters: {'q': ?recherche, 'limite': limite}),
        (d) => _liste(d, FicheChauffeur.fromJson),
      );

  Future<FicheChauffeur> chauffeur(String id) =>
      _appel(() => _dio.get('/chauffeurs/$id'), (d) => FicheChauffeur.fromJson(d as Map<String, dynamic>));

  Future<SituationChauffeur> situation(String chauffeurId) => _appel(
        () => _dio.get('/chauffeurs/$chauffeurId/situation'),
        (d) => SituationChauffeur.fromJson(d as Map<String, dynamic>),
      );

  Future<Historique> historique(String chauffeurId) => _appel(
        () => _dio.get('/chauffeurs/$chauffeurId/historique'),
        (d) => Historique.fromJson(d as Map<String, dynamic>),
      );

  Future<FicheChauffeur> modifierCredit(String chauffeurId, {int? plafondPersonnalise, required bool retenueAutorisee}) =>
      _appel(
        () => _dio.patch('/chauffeurs/$chauffeurId/credit',
            data: {'plafondPersonnalise': plafondPersonnalise, 'retenueAutorisee': retenueAutorisee}),
        (d) => FicheChauffeur.fromJson(d as Map<String, dynamic>),
      );

  Future<List<DetteEnRetard>> dettesEnRetard() =>
      _appel(() => _dio.get('/dettes/en-retard'), (d) => _liste(d, DetteEnRetard.fromJson));

  Future<TableauDeBord> tableauDeBord() =>
      _appel(() => _dio.get('/rapports/tableau-de-bord'), (d) => TableauDeBord.fromJson(d as Map<String, dynamic>));

  Future<List<Notification>> alertes() => _appel(() => _dio.get('/alertes'), (d) => _liste(d, Notification.fromJson));

  Future<void> marquerAlerteLue(String id) => _appel(() => _dio.post('/alertes/$id/lue'), (_) {});

  Future<EtatIntegration> etatIntegration() =>
      _appel(() => _dio.get('/yango/sync'), (d) => EtatIntegration.fromJson(d as Map<String, dynamic>));

  Future<void> forcerSynchronisation(String flux, {bool complete = false}) =>
      _appel(() => _dio.post('/yango/sync/$flux', queryParameters: {'complete': complete}), (_) {});

  Future<void> relancerOperation(String id) => _appel(() => _dio.post('/yango/operations/$id/relance'), (_) {});
}
