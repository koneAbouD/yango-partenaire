import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/etat_yango_pro.dart';

/// L'application Yango Pro de ce téléphone (ADR 0038). Le système interdit d'en effacer les données nous-mêmes :
/// on ne peut qu'ouvrir ses réglages, l'application ou sa page dans le magasin.
abstract interface class YangoProRepository {
  Future<Either<Failure, EtatYangoPro>> etat();

  /// Fiche de Yango Pro dans les réglages du téléphone (Android).
  Future<Either<Failure, Unit>> ouvrirReglages();

  Future<Either<Failure, Unit>> ouvrir();

  /// Page de Yango Pro dans Google Play ou l'App Store.
  Future<Either<Failure, Unit>> ouvrirMagasin();
}
