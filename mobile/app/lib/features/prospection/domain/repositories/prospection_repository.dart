import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../entities/brouillon.dart';
import '../entities/etape_inscription.dart';
import '../entities/gains.dart';
import '../entities/inscription.dart';
import '../entities/profil_chauffeur.dart';
import '../entities/statut_inscription.dart';
import '../entities/vehicule_apporte.dart';
import '../../../chauffeur/domain/entities/modification_chauffeur.dart';

/// Prospection côté serveur : espace prospecteur et validation par le back-office.
abstract class ProspectionRepository {
  // ── Prospecteur ──
  Future<Either<Failure, Inscription>> inscrire(Brouillon brouillon);

  Future<Either<Failure, Unit>> envoyerPhoto(String inscriptionId, PhotoBrouillon photo, List<int> octets);

  Future<Either<Failure, Gains>> mesGains();

  Future<Either<Failure, List<Releve>>> mesReleves();

  /// Profil d'un chauffeur inscrit par le prospecteur connecté.
  Future<Either<Failure, ProfilChauffeur>> profilChauffeur(String inscriptionId);

  /// Corrige l'identité d'un chauffeur inscrit, pendant le délai qui suit l'envoi du dossier (ADR 0026).
  Future<Either<Failure, Unit>> modifierChauffeur(String inscriptionId, ModificationChauffeur modification);

  /// Affecte au chauffeur un véhicule du parc, retrouvé par sa plaque.
  Future<Either<Failure, Unit>> affecterVehicule(String inscriptionId, String plaque);

  /// Nouveau véhicule pour le chauffeur ; `true` si c'est une demande à valider par la gestion (ADR 0025).
  Future<Either<Failure, bool>> ajouterVehicule(String inscriptionId, VehiculeApporte vehicule);

  /// Nouveaux véhicules demandés par les prospecteurs (gestion), par statut ; en attente par défaut.
  Future<Either<Failure, List<DemandeVehicule>>> demandesVehicule(
      {Set<StatutDemandeVehicule> statuts = const {StatutDemandeVehicule.enAttente}});

  /// Accepter : le véhicule est créé chez Yango et lié au chauffeur.
  Future<Either<Failure, Unit>> accepterDemandeVehicule(String id);

  Future<Either<Failure, Unit>> refuserDemandeVehicule(String id, String motif);

  /// Autorise ou non un prospecteur à créer sans validation (administrateur).
  Future<Either<Failure, Prospecteur>> modifierCreationDirecte(String id, bool actif);

  // ── Back-office ──
  /// Dossiers dont le statut est l'un de [statuts] ; tous si vide.
  Future<Either<Failure, List<Inscription>>> inscriptions({Set<StatutInscription> statuts = const {}});

  Future<Either<Failure, Inscription>> inscription(String id);

  Future<Either<Failure, Identite>> identite(String id);

  /// Gestion : corrige l'identité du chauffeur d'un dossier, sans délai (chez Yango si le profil est créé).
  Future<Either<Failure, Inscription>> modifierDossier(String id, ModificationChauffeur modification);

  Future<Either<Failure, List<int>>> photo(String inscriptionId, String documentId);

  Future<Either<Failure, Inscription>> valider(String id);

  Future<Either<Failure, Inscription>> rejeter(String id, String motif);

  Future<Either<Failure, Inscription>> declarerFraude(String id, String motif);

  Future<Either<Failure, List<Prospecteur>>> prospecteurs();

  Future<Either<Failure, Prospecteur>> creerProspecteur(String nom, String telephone, String type,
      {bool creationDirecte = false});

  Future<Either<Failure, List<Releve>>> calculerCommissions(String mois);

  Future<Either<Failure, List<Releve>>> releves(String mois);

  Future<Either<Failure, Releve>> validerReleve(String id);

  Future<Either<Failure, Releve>> payerReleve(String id, String canal, String? reference);
}
