import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/brouillon.dart';
import '../entities/gains.dart';
import '../entities/inscription.dart';
import '../entities/statut_inscription.dart';

/// Prospection côté serveur : espace prospecteur et validation par le back-office.
abstract class ProspectionRepository {
  // ── Prospecteur ──
  Future<Either<Failure, Inscription>> inscrire(Brouillon brouillon);

  Future<Either<Failure, Unit>> envoyerPhoto(String inscriptionId, PhotoBrouillon photo, List<int> octets);

  Future<Either<Failure, Gains>> mesGains();

  Future<Either<Failure, List<Releve>>> mesReleves();

  // ── Back-office ──
  Future<Either<Failure, List<Inscription>>> inscriptions({StatutInscription? statut});

  Future<Either<Failure, Inscription>> inscription(String id);

  Future<Either<Failure, Identite>> identite(String id);

  Future<Either<Failure, List<int>>> photo(String inscriptionId, String documentId);

  Future<Either<Failure, Inscription>> valider(String id);

  Future<Either<Failure, Inscription>> rejeter(String id, String motif);

  Future<Either<Failure, Inscription>> declarerFraude(String id, String motif);

  Future<Either<Failure, List<Prospecteur>>> prospecteurs();

  Future<Either<Failure, Prospecteur>> creerProspecteur(String nom, String telephone, String type);

  Future<Either<Failure, List<Releve>>> calculerCommissions(String mois);

  Future<Either<Failure, List<Releve>>> releves(String mois);

  Future<Either<Failure, Releve>> validerReleve(String id);

  Future<Either<Failure, Releve>> payerReleve(String id, String canal, String? reference);
}
