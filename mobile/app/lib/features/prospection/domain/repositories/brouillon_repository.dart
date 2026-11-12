import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/brouillon.dart';

/// Dossiers saisis hors ligne, conservés sur le téléphone jusqu'à leur envoi complet.
abstract class BrouillonRepository {
  Future<Either<Failure, List<Brouillon>>> tous();

  Future<Either<Failure, Unit>> enregistrer(Brouillon brouillon);

  Future<Either<Failure, Unit>> supprimer(String id);

  Future<Either<Failure, List<int>>> lirePhoto(String chemin);

  /// Conserve une photo prise par l'appareil dans le stockage privé de l'application.
  Future<Either<Failure, String>> conserverPhoto(String brouillonId, String typeDocument, List<int> octets);

  /// Identifiant stable de l'appareil (signal anti-fraude « même appareil »).
  Future<String> identifiantAppareil();
}
