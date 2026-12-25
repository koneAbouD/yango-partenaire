import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/demande_numero.dart';
import '../entities/numero_a_verifier.dart';

abstract interface class ChangementNumeroRepository {
  /// Dernière demande du chauffeur connecté, `null` s'il n'en a jamais fait.
  Future<Either<Failure, DemandeNumero?>> maDemande();

  /// [jetonAppareil] sort du coffre chiffré : il prouve que le code d'accès a été saisi.
  Future<Either<Failure, DemandeNumero>> demander(String telephone,
      {required String jetonAppareil, required String appareilId});

  Future<Either<Failure, Unit>> annuler();

  /// Gestion : demande pour un chauffeur sans accès à l'application ; elle reste à vérifier.
  Future<Either<Failure, Unit>> creerPour(String chauffeurId, String telephone);

  Future<Either<Failure, List<NumeroAVerifier>>> aVerifier();

  Future<Either<Failure, Unit>> accepter(String id, VerificationNumero verification);

  Future<Either<Failure, Unit>> refuser(String id, String motif);
}
