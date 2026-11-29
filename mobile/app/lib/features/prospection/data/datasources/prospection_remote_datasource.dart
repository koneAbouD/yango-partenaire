import '../../../../core/network/api_client.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/gains.dart';
import '../../domain/entities/inscription.dart';
import '../models/prospection_models.dart';
import '../../domain/entities/profil_chauffeur.dart';
import '../../domain/entities/vehicule_apporte.dart';
import '../../../chauffeur/domain/entities/modification_chauffeur.dart';

class ProspectionRemoteDatasource {
  const ProspectionRemoteDatasource(this._client);

  final ApiClient _client;

  Future<Inscription> inscrire(Brouillon b) async =>
      InscriptionModel.fromJson(await _client.post('/prospects', b.versApi()) as Map<String, dynamic>);

  Future<void> envoyerPhoto(String inscriptionId, PhotoBrouillon photo, List<int> octets) =>
      _client.postFichier('/prospects/$inscriptionId/documents',
          champs: {
            'type': photo.type.code,
            'latitude': '${photo.latitude}',
            'longitude': '${photo.longitude}',
            'prisLe': photo.prisLe.toUtc().toIso8601String(),
          },
          octets: octets,
          nomFichier: '${photo.type.code.toLowerCase()}.jpg',
          contentType: 'image/jpeg');

  Future<ProfilChauffeur> profilChauffeur(String inscriptionId) async {
    final j = await _client.get('/prospecteurs/me/chauffeurs/$inscriptionId') as Map<String, dynamic>;
    final v = j['vehicule'] as Map<String, dynamic>?;
    final d = j['demandeVehicule'] as Map<String, dynamic>?;
    return ProfilChauffeur(
      inscription: InscriptionModel.fromJson(j['inscription'] as Map<String, dynamic>),
      profilCree: (j['profilCree'] ?? false) as bool,
      niveau: j['niveau'] as String?,
      workStatusYango: j['workStatusYango'] as String?,
      vehicule: v == null
          ? null
          : VehiculeActuel(
              immatriculation: (v['immatriculation'] ?? '') as String,
              marque: v['marque'] as String?,
              modele: v['modele'] as String?),
      demande: d == null ? null : DemandeVehicule.fromJson(d),
      modifiable: (j['modifiable'] ?? false) as bool,
      delaiModificationMinutes: (j['delaiModificationMinutes'] as num?)?.toInt(),
      modifiableJusqua: j['modifiableJusqua'] == null ? null : DateTime.parse(j['modifiableJusqua'] as String).toLocal(),
    );
  }

  Future<void> modifierChauffeur(String inscriptionId, ModificationChauffeur m) =>
      _client.patch('/prospecteurs/me/chauffeurs/$inscriptionId', m.versApi());

  Future<Inscription> modifierDossier(String id, ModificationChauffeur m) async =>
      InscriptionModel.fromJson(await _client.patch('/prospects/$id', m.versApi()) as Map<String, dynamic>);

  Future<void> affecterVehicule(String inscriptionId, String plaque) =>
      _client.put('/prospecteurs/me/chauffeurs/$inscriptionId/vehicule', {'immatriculation': plaque});

  /// `true` si l'ajout est une demande à valider par la gestion (ADR 0025).
  Future<bool> ajouterVehicule(String inscriptionId, VehiculeApporte v) async =>
      ((await _client.post('/prospecteurs/me/chauffeurs/$inscriptionId/vehicules', v.toJson()))
          as Map<String, dynamic>)['enAttente'] as bool? ?? false;

  Future<Gains> mesGains() async => GainsModel.fromJson(await _client.get('/prospecteurs/me/gains') as Map<String, dynamic>);

  Future<List<Releve>> mesReleves() async => ReleveModel.liste(await _client.get('/prospecteurs/me/releves'));

  /// Dossiers dont le statut est l'un de [statuts] (codes) ; tous si vide.
  Future<List<Inscription>> inscriptions(List<String> statuts) async => InscriptionModel.liste(
      await _client.get('/prospects', query: {if (statuts.isNotEmpty) 'statut': statuts.join(',')}));

  Future<Inscription> inscription(String id) async =>
      InscriptionModel.fromJson(await _client.get('/prospects/$id') as Map<String, dynamic>);

  Future<Identite> identite(String id) async {
    final j = await _client.get('/prospects/$id/identite') as Map<String, dynamic>;
    return Identite(
        telephone: j['telephone'] as String,
        numeroPermis: j['numeroPermis'] as String,
        numeroPiece: j['numeroPiece'] as String?);
  }

  Future<List<int>> photo(String inscriptionId, String documentId) =>
      _client.getOctets('/prospects/$inscriptionId/documents/$documentId');

  Future<Inscription> decider(String id, {required bool valider, String? motif}) async => InscriptionModel.fromJson(
      await _client.post('/prospects/$id/validation', {'decision': valider ? 'VALIDER' : 'REJETER', 'motif': ?motif})
          as Map<String, dynamic>);

  Future<Inscription> fraude(String id, String motif) async =>
      InscriptionModel.fromJson(await _client.post('/prospects/$id/fraude', {'motif': motif}) as Map<String, dynamic>);

  Future<List<Prospecteur>> prospecteurs() async =>
      ((await _client.get('/prospecteurs')) as List).map((e) => prospecteurDepuis(e as Map<String, dynamic>)).toList();

  /// Demandes de véhicules dont le statut est l'un de [statuts] (codes) ; en attente si vide.
  Future<List<DemandeVehicule>> demandesVehicule(List<String> statuts) async =>
      ((await _client.get('/vehicules/demandes', query: {if (statuts.isNotEmpty) 'statut': statuts.join(',')}))
              as List)
          .map((e) => DemandeVehicule.fromJson(e as Map<String, dynamic>))
          .toList();

  Future<void> accepterDemandeVehicule(String id) => _client.post('/vehicules/demandes/$id/acceptation');

  Future<void> refuserDemandeVehicule(String id, String motif) =>
      _client.post('/vehicules/demandes/$id/refus', {'motif': motif});

  Future<Prospecteur> modifierCreationDirecte(String id, bool actif) async => prospecteurDepuis(
      await _client.patch('/prospecteurs/$id/creation-directe', {'actif': actif}) as Map<String, dynamic>);

  Future<Prospecteur> creerProspecteur(String nom, String telephone, String type, {bool creationDirecte = false}) async =>
      prospecteurDepuis(await _client.post('/prospecteurs',
          {'nom': nom, 'telephone': telephone, 'type': type, 'creationDirecte': creationDirecte}) as Map<String, dynamic>);

  Future<List<Releve>> calculer(String mois) async =>
      ReleveModel.liste(await _client.post('/commissions/calcul', null, null, {'mois': mois}));

  Future<List<Releve>> releves(String mois) async =>
      ReleveModel.liste(await _client.get('/commissions/releves', query: {'mois': mois}));

  Future<Releve> validerReleve(String id) async =>
      ReleveModel.fromJson(await _client.post('/commissions/releves/$id/validation') as Map<String, dynamic>);

  Future<Releve> payerReleve(String id, String canal, String? reference) async => ReleveModel.fromJson(
      await _client.post('/commissions/releves/$id/paiement', {'canal': canal, 'reference': ?reference})
          as Map<String, dynamic>);
}
