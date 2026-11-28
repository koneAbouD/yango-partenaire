import 'dart:math';

import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';

import '../error/exception.dart';

/// Client HTTP de l'API `/api/v1` : ajoute le jeton, convertit les erreurs (RFC 7807) en exceptions.
class ApiClient {
  ApiClient(this._dio);

  final Dio _dio;

  /// Clé d'idempotence des POST d'argent : une relance réseau ne crée pas de doublon.
  static String nouvelleCle() {
    final alea = Random.secure();
    return List.generate(16, (_) => alea.nextInt(256).toRadixString(16).padLeft(2, '0')).join();
  }

  Future<dynamic> get(String chemin, {Map<String, dynamic>? query}) =>
      _envoyer(() => _dio.get(chemin, queryParameters: query));

  Future<dynamic> post(String chemin, [Object? corps, Map<String, String>? entetes, Map<String, dynamic>? query]) =>
      _envoyer(() => _dio.post(chemin, data: corps, queryParameters: query, options: Options(headers: entetes)));

  Future<dynamic> patch(String chemin, Object? corps) => _envoyer(() => _dio.patch(chemin, data: corps));

  Future<dynamic> put(String chemin, Object? corps) => _envoyer(() => _dio.put(chemin, data: corps));

  Future<dynamic> delete(String chemin) => _envoyer(() => _dio.delete(chemin));

  /// Envoi d'un fichier (`multipart/form-data`) avec des champs texte.
  Future<dynamic> postFichier(String chemin,
          {required Map<String, String> champs,
          required List<int> octets,
          required String nomFichier,
          required String contentType}) =>
      _envoyer(() => _dio.post(chemin,
          data: FormData.fromMap({
            ...champs,
            'fichier': MultipartFile.fromBytes(octets, filename: nomFichier, contentType: DioMediaType.parse(contentType)),
          })));

  /// Contenu binaire (photo d'un dossier).
  Future<List<int>> getOctets(String chemin) async =>
      (await _envoyer(() => _dio.get<List<int>>(chemin, options: Options(responseType: ResponseType.bytes)))) as List<int>;

  Future<dynamic> _envoyer(Future<Response<dynamic>> Function() requete) async {
    try {
      return (await requete()).data;
    } on DioException catch (e) {
      final reponse = e.response;
      if (reponse == null) {
        // Sans réponse lisible (réseau, délai, CORS sur le web) : la cause n'apparaît qu'ici.
        if (kDebugMode) debugPrint('Requête sans réponse : ${e.requestOptions.method} ${e.requestOptions.uri} — ${e.type} ${e.error ?? e.message ?? ''}');
        throw const NetworkException();
      }
      final corps = reponse.data;
      if (corps is Map<String, dynamic>) {
        throw ApiException(
          reponse.statusCode ?? 0,
          (corps['detail'] ?? corps['message'] ?? 'Erreur du serveur') as String,
          code: (corps['code'] ?? corps['title']) as String?,
        );
      }
      throw ApiException(reponse.statusCode ?? 0, 'Erreur du serveur (${reponse.statusCode}).');
    }
  }
}
