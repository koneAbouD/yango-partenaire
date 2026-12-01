/// Marques et modèles proposés à la saisie d'un véhicule (ADR 0033).
///
/// La Fleet API (`POST /v2/parks/vehicles/car`) attend `vehicle_specifications.brand` et `.model` écrits comme dans
/// son propre catalogue (« Mercedes-Benz », « E-klasse ») : une saisie libre (« toyota », « Mercedes ») crée un
/// véhicule mal rattaché, voire refusé. Les listes ci-dessous reprennent ces libellés pour les véhicules courants du
/// parc ivoirien ; elles sont embarquées pour que l'inscription hors ligne du prospecteur reste possible.
/// Ajouter une marque ou un modèle : l'écrire exactement comme Yango l'affiche dans la fiche du véhicule.
abstract final class CatalogueVehicules {
  /// Marques par ordre alphabétique, modèles dans l'ordre d'affichage.
  static const Map<String, List<String>> modelesParMarque = {
    'BYD': ['F3', 'Dolphin', 'Seagull'],
    'Changan': ['Alsvin', 'CS35', 'Eado'],
    'Chery': ['Arrizo 5', 'Tiggo 2', 'Tiggo 4', 'Tiggo 7'],
    'Chevrolet': ['Aveo', 'Captiva', 'Cruze', 'Lacetti', 'Spark'],
    'Dacia': ['Duster', 'Logan', 'Sandero'],
    'Ford': ['Escape', 'Fiesta', 'Focus', 'Fusion', 'Ranger'],
    'Geely': ['Coolray', 'Emgrand', 'Emgrand 7', 'GX3'],
    'Honda': ['Accord', 'City', 'Civic', 'CR-V', 'Fit', 'Jazz'],
    'Hyundai': ['Accent', 'Creta', 'Elantra', 'Grand i10', 'i10', 'i20', 'Santa Fe', 'Solaris', 'Sonata', 'Tucson'],
    'Kia': ['Cerato', 'K5', 'Optima', 'Picanto', 'Rio', 'Sorento', 'Soul', 'Sportage'],
    'Lexus': ['ES', 'GX', 'RX'],
    'Mazda': ['2', '3', '6', 'CX-5', 'Demio'],
    'Mercedes-Benz': ['C-klasse', 'E-klasse', 'GLK-klasse', 'ML-klasse', 'S-klasse'],
    'Mitsubishi': ['ASX', 'L200', 'Lancer', 'Outlander', 'Pajero'],
    'Nissan': ['Almera', 'Micra', 'Note', 'Qashqai', 'Sentra', 'Sunny', 'Tiida', 'X-Trail'],
    'Opel': ['Astra', 'Corsa', 'Vectra'],
    'Peugeot': ['206', '207', '208', '301', '307', '308', '406', '407', '508', '2008', '3008'],
    'Renault': ['Clio', 'Duster', 'Kwid', 'Logan', 'Megane', 'Sandero', 'Symbol'],
    'Suzuki': ['Alto', 'Celerio', 'Ciaz', 'Dzire', 'Ertiga', 'S-Presso', 'Swift', 'Vitara'],
    'Toyota': [
      'Auris', 'Avensis', 'Camry', 'Corolla', 'Hiace', 'Hilux', 'Land Cruiser', 'Land Cruiser Prado', 'Prius', 'RAV4',
      'Rush', 'Yaris',
    ],
    'Volkswagen': ['Golf', 'Jetta', 'Passat', 'Polo', 'Tiguan'],
  };

  /// Marques du catalogue ; [courante] (lue chez Yango, hors catalogue) est ajoutée en fin de liste pour rester choisie.
  static List<String> marques({String? courante}) => _avec(modelesParMarque.keys, courante);

  /// Modèles de [marque] ; [courant] (hors catalogue) est ajouté en fin de liste pour rester choisi.
  static List<String> modeles(String? marque, {String? courant}) =>
      marque == null ? const [] : _avec(modelesParMarque[marque] ?? const [], courant);

  /// Libellé du catalogue correspondant à [saisie], à la casse et aux espaces près (« toyota » → « Toyota »).
  static String? marqueConnue(String? saisie) => _trouver(modelesParMarque.keys, saisie);

  static String? modeleConnu(String? marque, String? saisie) =>
      marque == null ? null : _trouver(modelesParMarque[marque] ?? const [], saisie);

  static String _cle(String s) => s.toLowerCase().replaceAll(RegExp(r'[\s-]+'), '');

  static String? _trouver(Iterable<String> liste, String? saisie) {
    if (saisie == null || saisie.trim().isEmpty) return null;
    final cle = _cle(saisie);
    for (final v in liste) {
      if (_cle(v) == cle) return v;
    }
    return null;
  }

  static List<String> _avec(Iterable<String> liste, String? valeur) {
    final resultat = [...liste];
    if (valeur != null && valeur.trim().isNotEmpty && _trouver(resultat, valeur) == null) resultat.add(valeur.trim());
    return resultat;
  }
}
