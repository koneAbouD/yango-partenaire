import 'dart:convert';
import 'dart:io';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path_provider/path_provider.dart';
import 'package:uuid/uuid.dart';

import '../../domain/entities/brouillon.dart';

/// Brouillons dans le stockage chiffré du système (Keychain / Keystore) ; photos dans le répertoire privé de
/// l'application, supprimées avec le brouillon.
class BrouillonLocalDatasource {
  BrouillonLocalDatasource([FlutterSecureStorage? stockage]) : _stockage = stockage ?? const FlutterSecureStorage();

  static const _cle = 'prospection.brouillons';
  static const _cleAppareil = 'prospection.appareil';

  final FlutterSecureStorage _stockage;

  Future<List<Brouillon>> tous() async {
    final json = await _stockage.read(key: _cle);
    if (json == null) return [];
    return (jsonDecode(json) as List).map((b) => Brouillon.fromJson(b as Map<String, dynamic>)).toList();
  }

  Future<void> enregistrer(Brouillon brouillon) async {
    final liste = [...(await tous()).where((b) => b.id != brouillon.id), brouillon];
    await _stockage.write(key: _cle, value: jsonEncode(liste.map((b) => b.toJson()).toList()));
  }

  Future<void> supprimer(String id) async {
    final liste = await tous();
    for (final b in liste.where((b) => b.id == id)) {
      for (final p in b.photos) {
        final fichier = File(p.chemin);
        if (await fichier.exists()) await fichier.delete();
      }
    }
    await _stockage.write(
        key: _cle, value: jsonEncode(liste.where((b) => b.id != id).map((b) => b.toJson()).toList()));
  }

  Future<List<int>> lirePhoto(String chemin) => File(chemin).readAsBytes();

  Future<String> conserverPhoto(String brouillonId, String typeDocument, List<int> octets) async {
    final dossier = Directory('${(await getApplicationSupportDirectory()).path}/brouillons/$brouillonId');
    await dossier.create(recursive: true);
    final fichier = File('${dossier.path}/${typeDocument.toLowerCase()}.jpg');
    await fichier.writeAsBytes(octets, flush: true);
    return fichier.path;
  }

  Future<String> identifiantAppareil() async {
    final existant = await _stockage.read(key: _cleAppareil);
    if (existant != null) return existant;
    final nouveau = const Uuid().v4();
    await _stockage.write(key: _cleAppareil, value: nouveau);
    return nouveau;
  }
}
