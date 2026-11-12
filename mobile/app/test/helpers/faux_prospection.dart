import 'package:fpdart/fpdart.dart';
import 'package:partenaire/core/error/failure.dart';
import 'package:partenaire/features/prospection/domain/entities/brouillon.dart';
import 'package:partenaire/features/prospection/domain/repositories/brouillon_repository.dart';
import 'package:partenaire/features/prospection/domain/repositories/capture_repository.dart';

/// Brouillons en mémoire (pas de Keychain ni de système de fichiers en test).
class BrouillonsEnMemoire implements BrouillonRepository {
  final Map<String, Brouillon> brouillons = {};
  final Map<String, List<int>> fichiers = {};

  @override
  Future<Either<Failure, List<Brouillon>>> tous() async => Right(brouillons.values.toList());

  @override
  Future<Either<Failure, Unit>> enregistrer(Brouillon brouillon) async {
    brouillons[brouillon.id] = brouillon;
    return const Right(unit);
  }

  @override
  Future<Either<Failure, Unit>> supprimer(String id) async {
    brouillons.remove(id);
    return const Right(unit);
  }

  @override
  Future<Either<Failure, List<int>>> lirePhoto(String chemin) async => Right(fichiers[chemin] ?? const [1, 2, 3]);

  @override
  Future<Either<Failure, String>> conserverPhoto(String brouillonId, String typeDocument, List<int> octets) async {
    final chemin = '/memoire/$brouillonId/$typeDocument.jpg';
    fichiers[chemin] = octets;
    return Right(chemin);
  }

  @override
  Future<String> identifiantAppareil() async => 'appareil-test';
}

class FausseCapture implements CaptureRepository {
  @override
  Future<Either<Failure, PhotoCapturee?>> prendrePhoto() async => Right(PhotoCapturee(
      octets: const [0xFF, 0xD8, 0xFF], latitude: 5.348, longitude: -4.028, prisLe: DateTime.utc(2026, 11, 12, 8)));

  @override
  Future<Either<Failure, (double, double)>> position() async => const Right((5.348, -4.028));
}

Brouillon brouillonTest({String id = 'b1', bool dossierEnvoye = false, List<PhotoBrouillon>? photos}) => Brouillon(
      id: id,
      prenom: 'Awa',
      nom: 'Koné',
      telephone: '0701020304',
      numeroPermis: 'CI 1',
      numeroPiece: 'CNI 1',
      permisDelivreLe: DateTime(2020, 1, 15),
      permisExpireLe: DateTime(2030, 1, 15),
      saisieLe: DateTime.utc(2026, 11, 12, 8),
      appareilId: 'appareil-test',
      latitude: 5.348,
      longitude: -4.028,
      dossierEnvoye: dossierEnvoye,
      photos: photos ??
          [
            for (final t in ['PERMIS', 'PIECE_IDENTITE', 'PHOTO_CHAUFFEUR'])
              PhotoBrouillon.fromJson({
                'type': t, 'chemin': '/memoire/$id/$t.jpg', 'latitude': 5.348, 'longitude': -4.028,
                'prisLe': '2026-11-12T08:00:00Z',
              }),
          ],
    );

Map<String, Object?> inscriptionJson(String id, String statut, {List<String> signaux = const []}) => {
      'id': id, 'prospecteurId': 'p1', 'statut': statut, 'prenom': 'Awa', 'nom': 'Koné',
      'telephoneMasque': '••••••••••0304', 'soumiseLe': '2026-11-12T08:00:00Z', 'signauxFraude': signaux,
      'documents': <Object>[],
    };
