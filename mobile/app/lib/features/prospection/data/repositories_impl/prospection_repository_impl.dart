import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/etape_inscription.dart';
import '../../domain/entities/gains.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/entities/statut_inscription.dart';
import '../../domain/repositories/prospection_repository.dart';
import '../../domain/entities/profil_chauffeur.dart';
import '../../domain/entities/vehicule_apporte.dart';
import '../../../chauffeur/domain/entities/modification_chauffeur.dart';
import '../datasources/prospection_remote_datasource.dart';

class ProspectionRepositoryImpl implements ProspectionRepository {
  const ProspectionRepositoryImpl(this._d);

  final ProspectionRemoteDatasource _d;

  @override
  Future<Either<Failure, Inscription>> inscrire(Brouillon brouillon) => capturer(() => _d.inscrire(brouillon));

  @override
  Future<Either<Failure, Unit>> envoyerPhoto(String inscriptionId, PhotoBrouillon photo, List<int> octets) =>
      capturer(() async {
        await _d.envoyerPhoto(inscriptionId, photo, octets);
        return unit;
      });

  @override
  Future<Either<Failure, Gains>> mesGains() => capturer(_d.mesGains);

  @override
  Future<Either<Failure, List<Releve>>> mesReleves() => capturer(_d.mesReleves);

  @override
  Future<Either<Failure, ProfilChauffeur>> profilChauffeur(String inscriptionId) =>
      capturer(() => _d.profilChauffeur(inscriptionId));

  @override
  Future<Either<Failure, Unit>> modifierChauffeur(String inscriptionId, ModificationChauffeur modification) =>
      capturer(() async {
        await _d.modifierChauffeur(inscriptionId, modification);
        return unit;
      });

  @override
  Future<Either<Failure, Inscription>> modifierDossier(String id, ModificationChauffeur modification) =>
      capturer(() => _d.modifierDossier(id, modification));

  @override
  Future<Either<Failure, Unit>> affecterVehicule(String inscriptionId, String plaque) => capturer(() async {
        await _d.affecterVehicule(inscriptionId, plaque);
        return unit;
      });

  @override
  Future<Either<Failure, bool>> ajouterVehicule(String inscriptionId, VehiculeApporte vehicule) =>
      capturer(() => _d.ajouterVehicule(inscriptionId, vehicule));

  @override
  Future<Either<Failure, List<DemandeVehicule>>> demandesVehicule(
          {Set<StatutDemandeVehicule> statuts = const {StatutDemandeVehicule.enAttente}}) =>
      capturer(() => _d.demandesVehicule([for (final s in statuts) s.code]));

  @override
  Future<Either<Failure, Unit>> accepterDemandeVehicule(String id) => capturer(() async {
        await _d.accepterDemandeVehicule(id);
        return unit;
      });

  @override
  Future<Either<Failure, Unit>> refuserDemandeVehicule(String id, String motif) => capturer(() async {
        await _d.refuserDemandeVehicule(id, motif);
        return unit;
      });

  @override
  Future<Either<Failure, Prospecteur>> modifierCreationDirecte(String id, bool actif) =>
      capturer(() => _d.modifierCreationDirecte(id, actif));

  @override
  Future<Either<Failure, List<Inscription>>> inscriptions({Set<StatutInscription> statuts = const {}}) =>
      capturer(() => _d.inscriptions([for (final s in statuts) s.code]));

  @override
  Future<Either<Failure, Inscription>> inscription(String id) => capturer(() => _d.inscription(id));

  @override
  Future<Either<Failure, Identite>> identite(String id) => capturer(() => _d.identite(id));

  @override
  Future<Either<Failure, List<int>>> photo(String inscriptionId, String documentId) =>
      capturer(() => _d.photo(inscriptionId, documentId));

  @override
  Future<Either<Failure, Inscription>> valider(String id) => capturer(() => _d.decider(id, valider: true));

  @override
  Future<Either<Failure, Inscription>> rejeter(String id, String motif) =>
      capturer(() => _d.decider(id, valider: false, motif: motif));

  @override
  Future<Either<Failure, Inscription>> declarerFraude(String id, String motif) => capturer(() => _d.fraude(id, motif));

  @override
  Future<Either<Failure, List<Prospecteur>>> prospecteurs() => capturer(_d.prospecteurs);

  @override
  Future<Either<Failure, Prospecteur>> creerProspecteur(String nom, String telephone, String type,
          {bool creationDirecte = false}) =>
      capturer(() => _d.creerProspecteur(nom, telephone, type, creationDirecte: creationDirecte));

  @override
  Future<Either<Failure, List<Releve>>> calculerCommissions(String mois) => capturer(() => _d.calculer(mois));

  @override
  Future<Either<Failure, List<Releve>>> releves(String mois) => capturer(() => _d.releves(mois));

  @override
  Future<Either<Failure, Releve>> validerReleve(String id) => capturer(() => _d.validerReleve(id));

  @override
  Future<Either<Failure, Releve>> payerReleve(String id, String canal, String? reference) =>
      capturer(() => _d.payerReleve(id, canal, reference));
}
