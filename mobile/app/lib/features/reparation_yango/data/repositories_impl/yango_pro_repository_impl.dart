import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';
import '../../domain/entities/etat_yango_pro.dart';
import '../../domain/repositories/yango_pro_repository.dart';

/// Canal natif (`YangoPro.kt`, `AppDelegate.swift`). [sortieAttendue] : passer par les réglages ou le magasin prend
/// du temps, cela ne doit pas verrouiller la session.
class YangoProRepositoryImpl implements YangoProRepository {
  const YangoProRepositoryImpl({required Future<T> Function<T>(Future<T> Function()) sortieAttendue})
      : _sortieAttendue = sortieAttendue;

  static const canal = MethodChannel('ci.tmk.partenaire/yango_pro');

  final Future<T> Function<T>(Future<T> Function()) _sortieAttendue;

  @override
  Future<Either<Failure, EtatYangoPro>> etat() async {
    try {
      final reponse = await canal.invokeMapMethod<String, Object?>('etat') ?? const {};
      return Right(EtatYangoPro(
        installe: reponse['installe'] == true,
        modele: '${reponse['marque']}'.toLowerCase() == 'samsung' ? ModeleReglages.samsung : ModeleReglages.android,
        icone: reponse['icone'] as Uint8List?,
      ));
    } catch (e) {
      return _echec('etat', e, 'Impossible de vérifier Yango Pro sur ce téléphone.');
    }
  }

  @override
  Future<Either<Failure, Unit>> ouvrirReglages() => _ouvrir('ouvrirReglages',
      'Ouvrez vous-même les réglages du téléphone, puis Applications, puis Yango Pro.');

  @override
  Future<Either<Failure, Unit>> ouvrir() => _ouvrir('ouvrir', 'Ouvrez Yango Pro depuis l\'écran d\'accueil du téléphone.');

  @override
  Future<Either<Failure, Unit>> ouvrirMagasin() =>
      _ouvrir('ouvrirMagasin', 'Cherchez « Yango Pro » dans le magasin d\'applications du téléphone.');

  Future<Either<Failure, Unit>> _ouvrir(String methode, String secours) async {
    try {
      final ouvert = await _sortieAttendue(() => canal.invokeMethod<bool>(methode));
      return ouvert ?? false ? const Right(unit) : Left(UnknownFailure(secours));
    } catch (e) {
      return _echec(methode, e, secours);
    }
  }

  static Left<Failure, T> _echec<T>(String methode, Object erreur, String message) {
    debugPrint('Yango Pro, $methode : $erreur');
    return Left(UnknownFailure(message));
  }
}
