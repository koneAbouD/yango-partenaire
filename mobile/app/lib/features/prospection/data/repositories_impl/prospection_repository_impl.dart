import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/gains.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/entities/statut_inscription.dart';
import '../../domain/repositories/prospection_repository.dart';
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
  Future<Either<Failure, List<Inscription>>> inscriptions({StatutInscription? statut}) =>
      capturer(() => _d.inscriptions(statut?.code));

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
  Future<Either<Failure, Prospecteur>> creerProspecteur(String nom, String telephone, String type) =>
      capturer(() => _d.creerProspecteur(nom, telephone, type));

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
