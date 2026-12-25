import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../../domain/entities/demande_numero.dart';

/// Dernier refus de changement de numéro annoncé sur ce téléphone, par compte : il ne s'annonce qu'une fois.
/// Stockage indisponible : retenu le temps de cette ouverture de l'application.
class RefusVusLocalDatasource {
  RefusVusLocalDatasource([this._stockage = const FlutterSecureStorage()]);

  final FlutterSecureStorage _stockage;
  final Map<String, String> _memoire = {};

  static String _cle(String compte) => 'numero.refus_vu.$compte';

  /// Un chauffeur n'a qu'une demande à la fois : sa date de création la désigne.
  static String _repere(DemandeNumero d) => d.creeLe.toUtc().toIso8601String();

  Future<bool> dejaVu(String compte, DemandeNumero demande) async {
    if (_memoire[compte] == _repere(demande)) return true;
    try {
      return await _stockage.read(key: _cle(compte)) == _repere(demande);
    } on Exception {
      return false;
    }
  }

  Future<void> retenir(String compte, DemandeNumero demande) async {
    _memoire[compte] = _repere(demande);
    try {
      await _stockage.write(key: _cle(compte), value: _repere(demande));
    } on Exception {
      // Au pire, ce refus sera annoncé encore une fois au prochain démarrage.
    }
  }
}
