import 'statut_inscription.dart';
import 'vehicule_apporte.dart';

/// Photo prise dans l'application (jamais importée de la galerie), géolocalisée et horodatée.
class PhotoBrouillon {
  const PhotoBrouillon({
    required this.type,
    required this.chemin,
    required this.latitude,
    required this.longitude,
    required this.prisLe,
    this.envoyee = false,
  });

  factory PhotoBrouillon.fromJson(Map<String, dynamic> j) => PhotoBrouillon(
        type: TypeDocument.depuis(j['type'] as String),
        chemin: j['chemin'] as String,
        latitude: (j['latitude'] as num).toDouble(),
        longitude: (j['longitude'] as num).toDouble(),
        prisLe: DateTime.parse(j['prisLe'] as String),
        envoyee: (j['envoyee'] ?? false) as bool,
      );

  final TypeDocument type;
  final String chemin;
  final double latitude;
  final double longitude;
  final DateTime prisLe;
  final bool envoyee;

  PhotoBrouillon marquerEnvoyee() =>
      PhotoBrouillon(type: type, chemin: chemin, latitude: latitude, longitude: longitude, prisLe: prisLe, envoyee: true);

  Map<String, dynamic> toJson() => {
        'type': type.code,
        'chemin': chemin,
        'latitude': latitude,
        'longitude': longitude,
        'prisLe': prisLe.toUtc().toIso8601String(),
        'envoyee': envoyee,
      };
}

/// Dossier saisi sur le téléphone, conservé tant qu'il n'est pas entièrement envoyé (hors ligne possible).
/// L'[id] est généré à la saisie : un renvoi après coupure ne crée pas de doublon côté serveur.
class Brouillon {
  const Brouillon({
    required this.id,
    required this.prenom,
    required this.nom,
    required this.telephone,
    required this.numeroPermis,
    this.numeroPiece,
    required this.permisDelivreLe,
    required this.permisExpireLe,
    required this.saisieLe,
    required this.appareilId,
    this.dateNaissance,
    this.latitude,
    this.longitude,
    this.vehicule,
    this.photos = const [],
    this.dossierEnvoye = false,
    this.derniereErreur,
  });

  factory Brouillon.fromJson(Map<String, dynamic> j) => Brouillon(
        id: j['id'] as String,
        prenom: j['prenom'] as String,
        nom: j['nom'] as String,
        telephone: j['telephone'] as String,
        numeroPermis: j['numeroPermis'] as String,
        numeroPiece: j['numeroPiece'] as String?,
        permisDelivreLe: DateTime.parse(j['permisDelivreLe'] as String),
        permisExpireLe: DateTime.parse(j['permisExpireLe'] as String),
        saisieLe: DateTime.parse(j['saisieLe'] as String),
        appareilId: j['appareilId'] as String,
        dateNaissance: j['dateNaissance'] == null ? null : DateTime.parse(j['dateNaissance'] as String),
        latitude: (j['latitude'] as num?)?.toDouble(),
        longitude: (j['longitude'] as num?)?.toDouble(),
        vehicule: j['vehicule'] == null ? null : VehiculeApporte.fromJson(j['vehicule'] as Map<String, dynamic>),
        photos: ((j['photos'] ?? const []) as List).map((p) => PhotoBrouillon.fromJson(p as Map<String, dynamic>)).toList(),
        dossierEnvoye: (j['dossierEnvoye'] ?? false) as bool,
        derniereErreur: j['derniereErreur'] as String?,
      );

  final String id;
  final String prenom;
  final String nom;
  final String telephone;
  final String numeroPermis;
  final String? numeroPiece;
  final DateTime permisDelivreLe;
  final DateTime permisExpireLe;
  final DateTime saisieLe;
  final String appareilId;
  final DateTime? dateNaissance;
  final double? latitude;
  final double? longitude;

  /// Véhicule apporté (facultatif) : créé chez Yango puis lié au chauffeur.
  final VehiculeApporte? vehicule;
  final List<PhotoBrouillon> photos;
  final bool dossierEnvoye;
  final String? derniereErreur;

  String get nomComplet => '$prenom $nom';

  Brouillon copier({List<PhotoBrouillon>? photos, bool? dossierEnvoye, String? derniereErreur}) => Brouillon(
        id: id,
        prenom: prenom,
        nom: nom,
        telephone: telephone,
        numeroPermis: numeroPermis,
        numeroPiece: numeroPiece,
        permisDelivreLe: permisDelivreLe,
        permisExpireLe: permisExpireLe,
        saisieLe: saisieLe,
        appareilId: appareilId,
        dateNaissance: dateNaissance,
        latitude: latitude,
        longitude: longitude,
        vehicule: vehicule,
        photos: photos ?? this.photos,
        dossierEnvoye: dossierEnvoye ?? this.dossierEnvoye,
        derniereErreur: derniereErreur,
      );

  static String _jour(DateTime d) => d.toIso8601String().substring(0, 10);

  Map<String, dynamic> toJson() => {
        'id': id,
        'prenom': prenom,
        'nom': nom,
        'telephone': telephone,
        'numeroPermis': numeroPermis,
        'numeroPiece': numeroPiece,
        'permisDelivreLe': _jour(permisDelivreLe),
        'permisExpireLe': _jour(permisExpireLe),
        'saisieLe': saisieLe.toUtc().toIso8601String(),
        'appareilId': appareilId,
        'dateNaissance': dateNaissance == null ? null : _jour(dateNaissance!),
        'latitude': latitude,
        'longitude': longitude,
        'vehicule': vehicule?.toJson(),
        'photos': photos.map((p) => p.toJson()).toList(),
        'dossierEnvoye': dossierEnvoye,
        'derniereErreur': derniereErreur,
      };

  /// Corps de `POST /prospects`.
  Map<String, dynamic> versApi() => {
        'id': id,
        'prenom': prenom,
        'nom': nom,
        'telephone': telephone,
        'numeroPermis': numeroPermis,
        'numeroPiece': ?numeroPiece,
        'permisPays': 'civ',
        'permisDelivreLe': _jour(permisDelivreLe),
        'permisExpireLe': _jour(permisExpireLe),
        'dateNaissance': ?(dateNaissance == null ? null : _jour(dateNaissance!)),
        'latitude': ?latitude,
        'longitude': ?longitude,
        'appareilId': appareilId,
        'saisieLe': saisieLe.toUtc().toIso8601String(),
        'vehicule': ?vehicule?.toJson(),
      };
}
