/// Exception levée par la couche réseau (datasource) quand le serveur répond une erreur.
/// Toujours convertie en [Failure] dans le repository.
class ApiException implements Exception {
  const ApiException(this.statusCode, this.message, {this.code});

  final int statusCode;
  final String message;

  /// Code métier RFC 7807 renvoyé par le backend (ex. `CREDIT_INSUFFISANT`).
  final String? code;

  @override
  String toString() => 'ApiException($statusCode, $code): $message';
}

/// Le serveur n'a pas répondu (pas de réseau, délai dépassé).
class NetworkException implements Exception {
  const NetworkException([this.message = 'Serveur injoignable. Vérifiez votre connexion.']);

  final String message;

  @override
  String toString() => message;
}
