import 'package:dio/dio.dart';

/// Erreur métier ou technique renvoyée par l'API (RFC 7807, champ `code`).
class ErreurApi implements Exception {
  ErreurApi({required this.statut, required this.code, required this.message});

  /// Convertit une [DioException] en message affichable en français.
  factory ErreurApi.depuis(DioException e) {
    final reponse = e.response;
    final corps = reponse?.data;
    if (corps is Map<String, dynamic>) {
      return ErreurApi(
        statut: reponse?.statusCode ?? 0,
        code: (corps['code'] ?? corps['title'] ?? 'ERREUR') as String,
        message: (corps['detail'] ?? corps['message'] ?? 'Erreur inattendue') as String,
      );
    }
    return switch (reponse?.statusCode) {
      401 => ErreurApi(statut: 401, code: 'NON_AUTHENTIFIE', message: 'Session expirée, reconnectez-vous.'),
      403 => ErreurApi(statut: 403, code: 'INTERDIT', message: 'Action non autorisée pour votre profil.'),
      null => ErreurApi(statut: 0, code: 'RESEAU', message: 'Serveur injoignable. Vérifiez votre connexion.'),
      final s => ErreurApi(statut: s, code: 'HTTP_$s', message: 'Erreur du serveur ($s).'),
    };
  }

  final int statut;
  final String code;
  final String message;

  @override
  String toString() => message;
}
