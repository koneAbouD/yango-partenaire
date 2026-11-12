import 'package:fpdart/fpdart.dart';

import '../../../../core/error/failure.dart';

/// Photo prise à l'instant par l'appareil photo, avec la position du téléphone.
class PhotoCapturee {
  const PhotoCapturee({required this.octets, required this.latitude, required this.longitude, required this.prisLe});

  final List<int> octets;
  final double latitude;
  final double longitude;
  final DateTime prisLe;
}

/// Appareil photo + géolocalisation. L'import depuis la galerie n'est pas proposé (section 6.6).
abstract class CaptureRepository {
  /// `Right(null)` si l'utilisateur annule la prise de vue.
  Future<Either<Failure, PhotoCapturee?>> prendrePhoto();

  /// Position actuelle, pour géolocaliser le dossier.
  Future<Either<Failure, (double, double)>> position();
}
