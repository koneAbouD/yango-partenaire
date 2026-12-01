/// Texte comparable : minuscules, sans accents (recherche et tri).
String sansAccents(String s) {
  const de = 'àâäáãçéèêëíìîïñóòôöõúùûüÿ';
  const vers = 'aaaaaceeeeiiiinooooouuuuy';
  final buffer = StringBuffer();
  for (final c in s.toLowerCase().split('')) {
    final i = de.indexOf(c);
    buffer.write(i < 0 ? c : vers[i]);
  }
  return buffer.toString();
}
