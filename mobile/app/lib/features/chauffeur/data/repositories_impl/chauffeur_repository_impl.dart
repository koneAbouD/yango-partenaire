import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/repositories/chauffeur_repository.dart';
import '../datasources/chauffeur_remote_datasource.dart';

class ChauffeurRepositoryImpl implements ChauffeurRepository {
  const ChauffeurRepositoryImpl(this._datasource);

  final ChauffeurRemoteDatasource _datasource;

  @override
  Future<Either<Failure, List<FicheChauffeur>>> rechercher(String texte) => capturer(() => _datasource.rechercher(texte));

  @override
  Future<Either<Failure, FicheChauffeur>> fiche(String id) => capturer(() => _datasource.fiche(id));

  @override
  Future<Either<Failure, FicheChauffeur>> modifierCredit(String id,
          {int? plafondPersonnalise, required bool retenueAutorisee}) =>
      capturer(() => _datasource.modifierCredit(id, plafondPersonnalise, retenueAutorisee));
}
