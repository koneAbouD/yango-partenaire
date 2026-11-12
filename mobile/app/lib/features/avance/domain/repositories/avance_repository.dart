import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/avance.dart';

abstract class AvanceRepository {
  /// Demande du chauffeur connecté ; [cle] évite un doublon en cas de relance réseau.
  Future<Either<Failure, Avance>> demander(int montant, {required String cle});

  /// Avance saisie par un gestionnaire pour un chauffeur.
  Future<Either<Failure, Avance>> demanderPour(String chauffeurId, int montant, {required String cle});

  Future<Either<Failure, Avance>> avance(String id);

  Future<Either<Failure, List<Avance>>> mesAvances();

  Future<Either<Failure, List<Avance>>> avances({String? statut, String? chauffeurId});

  Future<Either<Failure, Avance>> valider(String id);

  Future<Either<Failure, Avance>> refuser(String id, String motif);

  /// Remise de dette : un second administrateur doit confirmer.
  Future<Either<Failure, Avance>> annuler(String id, String motif);

  Future<Either<Failure, Avance>> passerEnContentieux(String id, String motif);
}
