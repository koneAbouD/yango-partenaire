import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/jetons.dart';

/// Authentification par le backend, comme VTC Manager (ADR 0013) : l'application n'appelle jamais Keycloak.
abstract interface class AuthRepository {
  /// Identifiant (nom, courriel ou numéro de téléphone) et mot de passe.
  Future<Either<Failure, Jetons>> connecter(String identifiant, String motDePasse);

  /// Code de connexion envoyé par WhatsApp (réponse identique que le numéro ait un compte ou non).
  Future<Either<Failure, Unit>> demanderCode(String telephone);

  Future<Either<Failure, Jetons>> verifierCode(String telephone, String code);

  Future<Either<Failure, Jetons>> rafraichir(String jetonRafraichissement);

  Future<Either<Failure, Unit>> deconnecter(String jetonRafraichissement);

  /// Utilisateur connecté : mot de passe pour se connecter ensuite sans code.
  Future<Either<Failure, Unit>> definirMotDePasse(String motDePasse);

  Future<Either<Failure, Unit>> motDePasseOublie(String email);
}
