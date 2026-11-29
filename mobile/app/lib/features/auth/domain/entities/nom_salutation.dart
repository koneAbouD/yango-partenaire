/// Nom des salutations de l'application : premier prénom puis nom (« Bonjour Abou Koné »).
///
/// Un prénom composé (« Abou Dramane ») ne garde que son premier mot. Renvoie `null` quand ni le prénom ni
/// le nom ne sont connus : l'écran salue alors sans nommer personne.
String? nomSalutation({String? prenom, String? nom}) {
  final premier = (prenom ?? '').trim().split(RegExp(r'\s+')).first;
  final complet = [premier, (nom ?? '').trim()].where((m) => m.isNotEmpty).join(' ');
  return complet.isEmpty ? null : complet;
}
