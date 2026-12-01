import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../../prospection/domain/entities/vehicule_apporte.dart';
import '../../../vehicule/domain/entities/vehicule.dart';
import '../entities/fiche_chauffeur.dart';
import '../entities/gestion_parc.dart';
import '../entities/modification_chauffeur.dart';

abstract class ChauffeurRepository {
  /// Chauffeurs dont le nom ou le téléphone contient [texte] (tous si vide), triés par nom ; au plus [limite].
  Future<Either<Failure, List<FicheChauffeur>>> rechercher(String texte, {int limite = 50});

  Future<Either<Failure, FicheChauffeur>> fiche(String id);

  /// Chauffeur ajouté par la gestion ; renvoie l'identifiant du dossier (ADR 0023).
  Future<Either<Failure, String>> ajouter(NouveauChauffeur chauffeur);

  /// Véhicules du parc dont la plaque, la marque ou le modèle contient [texte] (tous si vide) ; au plus [limite].
  Future<Either<Failure, List<VehiculeParc>>> vehicules(String texte, {int limite = 200});

  /// Fiche d'un véhicule du parc, lue chez Yango (ADR 0031).
  Future<Either<Failure, FicheVehicule>> ficheVehicule(String yangoCarId);

  /// Véhicule modifié chez Yango puis ici ; renvoie la fiche à jour.
  Future<Either<Failure, FicheVehicule>> modifierVehicule(String yangoCarId, ModificationVehicule modification);

  /// Véhicule créé chez Yango, lié à [chauffeurId] s'il est donné.
  Future<Either<Failure, VehiculeParc>> ajouterVehicule(VehiculeApporte vehicule, {String? chauffeurId});

  /// Véhicule lié au chauffeur chez Yango, `null` s'il n'en a pas.
  Future<Either<Failure, Vehicule?>> vehiculeDe(String id);

  /// Lie au chauffeur le véhicule du parc portant [immatriculation], à la place du sien s'il en a un (ADR 0030).
  Future<Either<Failure, Vehicule>> affecterVehicule(String id, String immatriculation);

  /// Identité lue chez Yango (permis, dates) pour préremplir la modification ; lecture tracée (ADR 0032).
  Future<Either<Failure, IdentiteChauffeur>> identite(String id);

  /// Identité d'un chauffeur du parc, modifiée chez Yango puis ici, sans délai (ADR 0026).
  Future<Either<Failure, FicheChauffeur>> modifier(String id, ModificationChauffeur modification);

  /// Plafond personnalisé (`null` = plafond du niveau) et retenue automatique (administrateur).
  Future<Either<Failure, FicheChauffeur>> modifierCredit(String id,
      {int? plafondPersonnalise, required bool retenueAutorisee});
}
