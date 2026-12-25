import 'dart:typed_data';

/// Présentation des réglages : elle décide des écrans montrés dans le guide.
enum ModeleReglages { samsung, android }

/// Ce que l'on sait de Yango Pro sur ce téléphone.
class EtatYangoPro {
  const EtatYangoPro({required this.installe, this.modele = ModeleReglages.android, this.icone});

  final bool installe;
  final ModeleReglages modele;

  /// Vraie icône de l'application installée (PNG), pour que le guide ressemble au téléphone du chauffeur.
  final Uint8List? icone;
}
