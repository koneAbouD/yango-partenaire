import 'package:fpdart/fpdart.dart';

import 'exception.dart';

/// Erreurs présentées à l'utilisateur, renvoyées par les repositories dans un `Either<Failure, T>`.
sealed class Failure implements Exception {
  const Failure(this.message);

  final String message;

  /// Convertit une exception de la couche data.
  factory Failure.depuis(Object erreur) => switch (erreur) {
        // Refus métier de l'authentification (identifiants, code OTP) : le message du backend est parlant.
        ApiException(statusCode: 401, :final message, code: final String code) => AuthFailure(message, code),
        ApiException(statusCode: 401) => const AuthFailure(),
        ApiException(statusCode: 403) => const AccesRefuseFailure(),
        ApiException(statusCode: 404, :final message) => NotFoundFailure(message),
        ApiException(:final statusCode, :final message, :final code) =>
          ServerFailure(message, statusCode: statusCode, code: code),
        NetworkException(:final message) => NetworkFailure(message),
        Failure() => erreur,
        _ => const UnknownFailure(),
      };

  @override
  String toString() => message;
}

class NetworkFailure extends Failure {
  const NetworkFailure([super.message = 'Serveur injoignable. Vérifiez votre connexion.']);
}

/// Erreur métier ou serveur ; [code] reprend le code RFC 7807 (ex. `CREDIT_INSUFFISANT`).
class ServerFailure extends Failure {
  const ServerFailure(super.message, {this.statusCode, this.code});

  final int? statusCode;
  final String? code;
}

class NotFoundFailure extends Failure {
  const NotFoundFailure([super.message = 'Ressource introuvable.']);
}

class AuthFailure extends Failure {
  const AuthFailure([super.message = 'Session expirée, reconnectez-vous.', this.code]);

  final String? code;

  /// Refus définitifs, dont le message est à montrer : numéro changé (ADR 0037), compte ouvert sur un autre téléphone
  /// (ADR 0042). Le code d'accès n'y peut rien, il faut ressaisir le numéro.
  static const definitifs = {'NUMERO_CHANGE', 'TELEPHONE_REMPLACE'};

  bool get definitif => definitifs.contains(code);
}

class AccesRefuseFailure extends Failure {
  const AccesRefuseFailure([super.message = 'Action non autorisée pour votre profil.']);
}

class UnknownFailure extends Failure {
  const UnknownFailure([super.message = 'Une erreur inattendue est survenue.']);
}

/// Exécute un appel de la couche data et convertit toute exception en [Failure].
Future<Either<Failure, T>> capturer<T>(Future<T> Function() appel) async {
  try {
    return Right(await appel());
  } catch (e) {
    return Left(Failure.depuis(e));
  }
}

extension EitherFutureX<T> on Future<Either<Failure, T>> {
  /// Pour les providers et les actions d'écran : la valeur, ou la [Failure] levée.
  Future<T> ouEchec() async => (await this).fold((f) => throw f, (v) => v);
}

/// Message lisible pour n'importe quelle erreur capturée.
String messageDe(Object erreur) => Failure.depuis(erreur).message;
