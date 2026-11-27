import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/jetons.dart';
import '../entities/resultat_connexion.dart';

/// Authentification par le backend, comme VTC Manager (ADR 0013) : l'application n'appelle jamais Keycloak.
abstract interface class AuthRepository {
  /// Identifiant (nom, courriel ou numéro de téléphone) et mot de passe.
  Future<Either<Failure, Jetons>> connecter(String identifiant, String motDePasse);

  /// Première connexion d'un chauffeur ou d'un prospecteur sur l'appareil, par son seul numéro (ADR 0015) :
  /// refusée si aucun chauffeur ni prospecteur actif ne porte ce numéro.
  Future<Either<Failure, ResultatConnexion>> connecterParTelephone(
      String telephone, String appareilId, String appareil);

  /// Suivi d'une connexion en attente de validation (ADR 0017).
  Future<Either<Failure, ResultatConnexion>> suivreDemande(DemandeValidation demande);

  Future<Either<Failure, Jetons>> rafraichir(String jetonRafraichissement);

  Future<Either<Failure, Unit>> deconnecter(String jetonRafraichissement);

  Future<Either<Failure, Unit>> motDePasseOublie(String email);
}
