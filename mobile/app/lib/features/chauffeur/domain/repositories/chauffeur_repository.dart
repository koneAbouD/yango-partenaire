import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/fiche_chauffeur.dart';

abstract class ChauffeurRepository {
  Future<Either<Failure, List<FicheChauffeur>>> rechercher(String texte);

  Future<Either<Failure, FicheChauffeur>> fiche(String id);

  /// Plafond personnalisé (`null` = plafond du niveau) et retenue automatique (administrateur).
  Future<Either<Failure, FicheChauffeur>> modifierCredit(String id,
      {int? plafondPersonnalise, required bool retenueAutorisee});
}
