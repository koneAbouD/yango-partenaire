/// Nom des salutations de l'application : premier prénom puis NOM en majuscules (« Bonjour Abou KONÉ »), quelle que
/// soit la casse d'origine.
///
/// Un prénom composé (« Abou Dramane ») ne garde que son premier mot. Renvoie `null` quand ni le prénom ni
/// le nom ne sont connus : l'écran salue alors sans nommer personne.
String? nomSalutation({String? prenom, String? nom}) {
  final premier = _capitales(_mots(prenom).firstOrNull ?? '');
  final complet = [premier, _mots(nom).join(' ').toUpperCase()].where((m) => m.isNotEmpty).join(' ');
  return complet.isEmpty ? null : complet;
}

/// Même présentation à partir d'un nom complet (« ABOU DRAMANE KONÉ »), quand prénom et nom ne sont pas séparés : le
/// premier mot est le prénom, le dernier le nom. Un numéro de téléphone est rendu tel quel.
String salutationNomComplet(String nomComplet) {
  final mots = _mots(nomComplet);
  if (mots.isEmpty || nomComplet.contains(RegExp(r'\d'))) return nomComplet;
  return nomSalutation(prenom: mots.first, nom: mots.length > 1 ? mots.last : null)!;
}

List<String> _mots(String? texte) => (texte ?? '').split(RegExp(r'\s+')).where((m) => m.isNotEmpty).toList();

/// « JEAN-MARC » → « Jean-Marc ».
String _capitales(String prenom) => prenom
    .split('-')
    .map((p) => p.isEmpty ? p : p[0].toUpperCase() + p.substring(1).toLowerCase())
    .join('-');
