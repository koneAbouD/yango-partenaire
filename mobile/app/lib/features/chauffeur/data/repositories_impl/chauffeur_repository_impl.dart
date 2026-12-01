import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../../prospection/domain/entities/vehicule_apporte.dart';
import '../../../vehicule/domain/entities/vehicule.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/entities/modification_chauffeur.dart';
import '../../domain/repositories/chauffeur_repository.dart';
import '../datasources/chauffeur_remote_datasource.dart';

class ChauffeurRepositoryImpl implements ChauffeurRepository {
  const ChauffeurRepositoryImpl(this._datasource);

  final ChauffeurRemoteDatasource _datasource;

  @override
  Future<Either<Failure, List<FicheChauffeur>>> rechercher(String texte, {int limite = 50}) =>
      capturer(() => _datasource.rechercher(texte, limite: limite));

  @override
  Future<Either<Failure, FicheChauffeur>> fiche(String id) => capturer(() => _datasource.fiche(id));

  @override
  Future<Either<Failure, String>> ajouter(NouveauChauffeur chauffeur) => capturer(() => _datasource.ajouter(chauffeur));

  @override
  Future<Either<Failure, List<VehiculeParc>>> vehicules(String texte, {int limite = 200}) =>
      capturer(() => _datasource.vehicules(texte, limite: limite));

  @override
  Future<Either<Failure, VehiculeParc>> ajouterVehicule(VehiculeApporte vehicule, {String? chauffeurId}) =>
      capturer(() => _datasource.ajouterVehicule(vehicule, chauffeurId));

  @override
  Future<Either<Failure, FicheVehicule>> ficheVehicule(String yangoCarId) =>
      capturer(() => _datasource.ficheVehicule(yangoCarId));

  @override
  Future<Either<Failure, FicheVehicule>> modifierVehicule(String yangoCarId, ModificationVehicule modification) =>
      capturer(() => _datasource.modifierVehicule(yangoCarId, modification));

  @override
  Future<Either<Failure, Vehicule?>> vehiculeDe(String id) => capturer(() => _datasource.vehiculeDe(id));

  @override
  Future<Either<Failure, Vehicule>> affecterVehicule(String id, String immatriculation) =>
      capturer(() => _datasource.affecterVehicule(id, immatriculation));

  @override
  Future<Either<Failure, IdentiteChauffeur>> identite(String id) => capturer(() => _datasource.identite(id));

  @override
  Future<Either<Failure, FicheChauffeur>> modifier(String id, ModificationChauffeur modification) =>
      capturer(() => _datasource.modifier(id, modification));

  @override
  Future<Either<Failure, FicheChauffeur>> modifierCredit(String id,
          {int? plafondPersonnalise, required bool retenueAutorisee}) =>
      capturer(() => _datasource.modifierCredit(id, plafondPersonnalise, retenueAutorisee));
}
