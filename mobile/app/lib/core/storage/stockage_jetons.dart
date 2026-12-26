import 'dart:math';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Jetons de la session en cours, dans le stockage sécurisé du système (Keychain, Keystore ; WebCrypto sur le
/// web). Avec un code d'accès, le jeton de rafraîchissement n'y reste en clair que pendant la session : à la
/// fermeture, seul le coffre chiffré de `tmk_pin` subsiste.
class StockageJetons {
  const StockageJetons([this._stockage = const FlutterSecureStorage()]);

  final FlutterSecureStorage _stockage;

  static const _acces = 'auth.jeton_acces';
  static const _rafraichissement = 'auth.jeton_rafraichissement';
  static const _expiration = 'auth.expiration_acces';
  static const _jetonAppareil = 'auth.jeton_appareil';
  static const _deconnexionVolontaire = 'auth.deconnexion_volontaire';

  /// Code oublié ou bloqué (ADR 0041) : la prochaine connexion attend un administrateur. Survit à la fermeture de
  /// l'application, sinon il suffirait de la relancer pour choisir un code sans validation.
  static const _codeOublie = 'auth.code_oublie';

  /// Demande de nouveau code en cours : numéro et suivi, pour reprendre l'attente si l'application est relancée.
  static const _demandeCode = 'auth.demande_code';

  /// Identifiant de ce téléphone (ADR 0017) : tiré au sort une fois, jamais effacé, ni à la déconnexion ni à
  /// l'oubli du code. Le backend reconnaît ainsi un téléphone déjà validé.
  static const _appareil = 'appareil.id';

  Future<void> enregistrer(
      {required String jetonAcces, String? jetonRafraichissement, int? expireDans, String? jetonAppareil}) async {
    await _stockage.write(key: _acces, value: jetonAcces);
    if (jetonAppareil != null && jetonAppareil.isNotEmpty) {
      await _stockage.write(key: _jetonAppareil, value: jetonAppareil);
    }
    if (jetonRafraichissement != null && jetonRafraichissement.isNotEmpty) {
      await _stockage.write(key: _rafraichissement, value: jetonRafraichissement);
    }
    if (expireDans != null) {
      await _stockage.write(
          key: _expiration, value: DateTime.now().add(Duration(seconds: expireDans)).toIso8601String());
    }
  }

  Future<void> enregistrerRafraichissement(String jeton) => _stockage.write(key: _rafraichissement, value: jeton);

  Future<String?> jetonAcces() => _stockage.read(key: _acces);

  Future<String?> jetonRafraichissement() => _stockage.read(key: _rafraichissement);

  /// Jeton de la session d'appareil (ADR 0029) ; comme les autres, en clair seulement pendant la session.
  Future<String?> jetonAppareil() => _stockage.read(key: _jetonAppareil);

  Future<DateTime?> expirationAcces() async {
    final valeur = await _stockage.read(key: _expiration);
    return valeur == null ? null : DateTime.tryParse(valeur);
  }

  Future<String> identifiantAppareil() async {
    final existant = await _stockage.read(key: _appareil);
    if (existant != null && existant.isNotEmpty) return existant;
    final alea = Random.secure();
    final nouveau = List.generate(16, (_) => alea.nextInt(256).toRadixString(16).padLeft(2, '0')).join();
    await _stockage.write(key: _appareil, value: nouveau);
    return nouveau;
  }

  Future<void> effacer() async {
    await _stockage.delete(key: _acces);
    await _stockage.delete(key: _rafraichissement);
    await _stockage.delete(key: _expiration);
    await _stockage.delete(key: _jetonAppareil);
  }

  Future<bool> codeOublie() async => await _stockage.read(key: _codeOublie) == 'oui';

  Future<void> marquerCodeOublie(bool valeur) =>
      valeur ? _stockage.write(key: _codeOublie, value: 'oui') : _stockage.delete(key: _codeOublie);

  Future<String?> demandeCode() => _stockage.read(key: _demandeCode);

  Future<void> enregistrerDemandeCode(String? contenu) => contenu == null
      ? _stockage.delete(key: _demandeCode)
      : _stockage.write(key: _demandeCode, value: contenu);

  /// Après une déconnexion volontaire, le coffre du code est conservé mais ne rouvre plus rien.
  Future<bool> deconnexionVolontaire() async => await _stockage.read(key: _deconnexionVolontaire) == 'oui';

  Future<void> marquerDeconnexionVolontaire(bool valeur) => valeur
      ? _stockage.write(key: _deconnexionVolontaire, value: 'oui')
      : _stockage.delete(key: _deconnexionVolontaire);
}
