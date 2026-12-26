import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:fpdart/fpdart.dart';
import 'package:geolocator/geolocator.dart';
import 'package:image_picker/image_picker.dart';

import '../../../../core/error/failure.dart';
import '../../domain/repositories/capture_repository.dart';

/// [sortieAttendue] enveloppe l'ouverture de l'appareil photo : l'application passe en arrière-plan le temps de
/// la prise de vue, sans que cela verrouille la session.
class CaptureRepositoryImpl implements CaptureRepository {
  CaptureRepositoryImpl({ImagePicker? picker, Future<T> Function<T>(Future<T> Function())? sortieAttendue})
      : _picker = picker ?? ImagePicker(),
        _sortieAttendue = sortieAttendue ?? _directe;

  final ImagePicker _picker;
  final Future<T> Function<T>(Future<T> Function()) _sortieAttendue;

  static Future<T> _directe<T>(Future<T> Function() action) => action();

  @override
  Future<Either<Failure, PhotoCapturee?>> prendrePhoto() async {
    final position = await this.position();
    if (position.isLeft()) return Left(position.getLeft().toNullable()!);
    try {
      final image = await _sortieAttendue(
          () => _picker.pickImage(source: ImageSource.camera, maxWidth: 1600, imageQuality: 70));
      if (image == null) return const Right(null);
      final (latitude, longitude) = position.getRight().toNullable()!;
      return Right(PhotoCapturee(
          octets: await image.readAsBytes(), latitude: latitude, longitude: longitude, prisLe: DateTime.now()));
    } on PlatformException catch (e) {
      debugPrint('Prise de photo impossible : ${e.code} ${e.message}');
      return Left(UnknownFailure(e.code == 'camera_access_denied'
          ? 'Autorisez l\'appareil photo pour cette application dans les réglages du téléphone.'
          : 'Appareil photo indisponible (${e.code}).'));
    } catch (e) {
      debugPrint('Prise de photo impossible : $e');
      return const Left(UnknownFailure('Appareil photo indisponible.'));
    }
  }

  @override
  Future<Either<Failure, (double, double)>> position() async {
    try {
      if (!await Geolocator.isLocationServiceEnabled()) {
        return const Left(UnknownFailure('Activez la localisation du téléphone pour prendre la photo.'));
      }
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied || permission == LocationPermission.deniedForever) {
        return const Left(UnknownFailure('La localisation est nécessaire pour géolocaliser les photos.'));
      }
      final p = await Geolocator.getCurrentPosition(
          locationSettings: const LocationSettings(accuracy: LocationAccuracy.high, timeLimit: Duration(seconds: 20)));
      return Right((p.latitude, p.longitude));
    } catch (e) {
      return const Left(UnknownFailure('Position introuvable. Réessayez à découvert.'));
    }
  }
}
