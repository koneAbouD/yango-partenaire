import '../../../../core/error/failure.dart';
import '../entities/brouillon.dart';
import '../repositories/brouillon_repository.dart';
import '../repositories/prospection_repository.dart';

/// Résultat d'un envoi : dossiers entièrement envoyés et dossiers restés sur le téléphone.
class BilanEnvoi {
  const BilanEnvoi({required this.envoyes, required this.enAttente, this.erreurs = const []});

  final int envoyes;
  final int enAttente;
  final List<String> erreurs;
}

/// Envoie les brouillons : dossier d'abord (idempotent), puis chaque photo non encore envoyée. Un brouillon
/// n'est supprimé du téléphone qu'une fois tout envoyé ; une coupure reprend là où elle s'est arrêtée.
class EnvoyerBrouillonsUseCase {
  const EnvoyerBrouillonsUseCase(this._serveur, this._local);

  final ProspectionRepository _serveur;
  final BrouillonRepository _local;

  Future<BilanEnvoi> executer() async {
    final brouillons = (await _local.tous()).getOrElse((_) => const []);
    var envoyes = 0;
    final erreurs = <String>[];
    for (final brouillon in brouillons) {
      final erreur = await _envoyer(brouillon);
      if (erreur == null) {
        envoyes++;
      } else {
        erreurs.add('${brouillon.nomComplet} : ${erreur.message}');
      }
    }
    return BilanEnvoi(envoyes: envoyes, enAttente: brouillons.length - envoyes, erreurs: erreurs);
  }

  Future<Failure?> _envoyer(Brouillon brouillon) async {
    var courant = brouillon;
    if (!courant.dossierEnvoye) {
      final resultat = await _serveur.inscrire(courant);
      if (resultat.isLeft()) {
        return _echec(courant, resultat.getLeft().toNullable()!);
      }
      courant = courant.copier(dossierEnvoye: true);
      await _local.enregistrer(courant);
    }
    final photos = [...courant.photos];
    for (var i = 0; i < photos.length; i++) {
      if (photos[i].envoyee) continue;
      final octets = await _local.lirePhoto(photos[i].chemin);
      if (octets.isLeft()) {
        return _echec(courant, octets.getLeft().toNullable()!);
      }
      final envoi = await _serveur.envoyerPhoto(courant.id, photos[i], octets.getRight().toNullable()!);
      if (envoi.isLeft()) {
        return _echec(courant.copier(photos: photos), envoi.getLeft().toNullable()!);
      }
      photos[i] = photos[i].marquerEnvoyee();
      courant = courant.copier(photos: photos);
      await _local.enregistrer(courant);
    }
    await _local.supprimer(courant.id);
    return null;
  }

  Future<Failure> _echec(Brouillon brouillon, Failure failure) async {
    await _local.enregistrer(brouillon.copier(derniereErreur: failure.message));
    return failure;
  }
}
