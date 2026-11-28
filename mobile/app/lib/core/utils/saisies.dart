import 'package:flutter/services.dart';

/// Règles de saisie de l'application (ADR 0020), alignées sur `Saisies` côté serveur : les filtres empêchent de taper
/// un caractère interdit, les validateurs expliquent ce qui manque. Le serveur refait les mêmes contrôles.
abstract final class Saisies {
  static final _nomPersonne = RegExp(r"^\p{L}(?:[\p{L}' .-]{0,58}[\p{L}.])?$", unicode: true);
  static final _libelle = RegExp(r"^[\p{L}\p{N}][\p{L}\p{N} '.,&()/+%-]{0,79}$", unicode: true);
  static final _marqueModele = RegExp(r"^[\p{L}\p{N}][\p{L}\p{N} .'+-]{0,39}$", unicode: true);
  static final _document = RegExp(r'^[A-Za-z0-9][A-Za-z0-9 ./-]{2,29}$');
  static final _reference = RegExp(r'^[A-Za-z0-9][A-Za-z0-9 ._/:#-]{0,59}$');

  /// Plaques ivoiriennes, une fois normalisées : actuelle (AB123AB01), provisoire (123456WWCI01), ancienne (1234AB01).
  static final _plaques = [
    RegExp(r'^[A-Z]{2}\d{3}[A-Z]{2}\d{2}$'),
    RegExp(r'^\d{4,6}WW[A-Z]{2}\d{2}$'),
    RegExp(r'^\d{4}[A-Z]{2}\d{2}$'),
  ];

  static const messagePlaque = 'Formats : AB-123-AB-01, 123456 WW CI 01 ou 1234 AB 01';

  // ── Filtres de frappe ───────────────────────────────────────────────────────

  /// Nom ou prénom : lettres, espaces, apostrophes, tirets, points.
  static final List<TextInputFormatter> nom = [
    FilteringTextInputFormatter.allow(RegExp(r"[\p{L}' .-]", unicode: true)),
    const _SansDoublesEspaces(),
    LengthLimitingTextInputFormatter(60),
  ];

  /// Libellé, nom d'organisation.
  static final List<TextInputFormatter> libelle = [
    FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '.,&()/+%-]", unicode: true)),
    const _SansDoublesEspaces(),
    LengthLimitingTextInputFormatter(80),
  ];

  /// Numéro de permis ou de pièce, en majuscules.
  static final List<TextInputFormatter> document = [
    FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9 ./-]')),
    const _Majuscules(),
    const _SansDoublesEspaces(),
    LengthLimitingTextInputFormatter(30),
  ];

  static final List<TextInputFormatter> marqueModele = [
    FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} .'+-]", unicode: true)),
    const _SansDoublesEspaces(),
    LengthLimitingTextInputFormatter(40),
  ];

  /// Plaque : majuscules, lettres et chiffres seulement (« AB-123-AB-01 » devient « AB123AB01 »).
  static final List<TextInputFormatter> plaque = [const _Plaque()];

  static final List<TextInputFormatter> reference = [
    FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9 ._/:#-]')),
    const _Majuscules(),
    LengthLimitingTextInputFormatter(60),
  ];

  /// Code court (promotion, parrainage).
  static final List<TextInputFormatter> code = [
    FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9_-]')),
    LengthLimitingTextInputFormatter(40),
  ];

  /// Texte libre (motif) : 500 caractères, sans chevrons.
  static final List<TextInputFormatter> texteLibre = [
    FilteringTextInputFormatter.deny(RegExp(r'[<>\x00-\x08\x0B-\x1F\x7F\u200B-\u200F\u202A-\u202E]')),
    LengthLimitingTextInputFormatter(500),
  ];

  /// Montant en FCFA : chiffres seulement, 8 au plus.
  static final List<TextInputFormatter> montant = [
    FilteringTextInputFormatter.digitsOnly,
    LengthLimitingTextInputFormatter(8),
  ];

  // ── Normalisation et validateurs ────────────────────────────────────────────

  /// Espaces de bord ôtés, espaces répétés réduits.
  static String nettoyer(String saisie) => saisie.trim().replaceAll(RegExp(r'\s+'), ' ');

  /// Plaque sans espaces ni ponctuation, en majuscules.
  static String normaliserPlaque(String saisie) => saisie.toUpperCase().replaceAll(RegExp(r'[^A-Z0-9]'), '');

  static String? validerNom(String? v) {
    final s = nettoyer(v ?? '');
    if (s.isEmpty) return 'Obligatoire';
    return _nomPersonne.hasMatch(s) ? null : 'Lettres seulement (tirets et apostrophes admis)';
  }

  static String? validerLibelle(String? v) {
    final s = nettoyer(v ?? '');
    if (s.isEmpty) return 'Obligatoire';
    return _libelle.hasMatch(s) ? null : 'Lettres, chiffres et ponctuation courante';
  }

  static String? validerDocument(String? v, {bool obligatoire = true}) {
    final s = nettoyer(v ?? '');
    if (s.isEmpty) return obligatoire ? 'Obligatoire' : null;
    return _document.hasMatch(s) ? null : 'Lettres et chiffres, 3 à 30 caractères';
  }

  static String? validerMarqueModele(String? v) {
    final s = nettoyer(v ?? '');
    if (s.isEmpty) return 'Obligatoire';
    return _marqueModele.hasMatch(s) ? null : 'Lettres et chiffres';
  }

  static String? validerPlaque(String? v) {
    final s = normaliserPlaque(v ?? '');
    if (s.isEmpty) return 'Obligatoire';
    return _plaques.any((p) => p.hasMatch(s)) ? null : messagePlaque;
  }

  static String? validerReference(String? v, {bool obligatoire = false}) {
    final s = nettoyer(v ?? '');
    if (s.isEmpty) return obligatoire ? 'Obligatoire' : null;
    return _reference.hasMatch(s) ? null : 'Lettres, chiffres et . _ / : # -';
  }

  /// Montant entier, strictement positif, au plus [max].
  static String? validerMontant(String? v, {int max = 10000000}) {
    final montant = int.tryParse((v ?? '').trim());
    if (montant == null || montant <= 0) return 'Montant en FCFA attendu';
    return montant > max ? 'Montant trop élevé' : null;
  }
}

class _Majuscules extends TextInputFormatter {
  const _Majuscules();

  @override
  TextEditingValue formatEditUpdate(TextEditingValue ancien, TextEditingValue nouveau) =>
      nouveau.copyWith(text: nouveau.text.toUpperCase());
}

/// Deux espaces de suite n'en font qu'un ; pas d'espace en tête.
class _SansDoublesEspaces extends TextInputFormatter {
  const _SansDoublesEspaces();

  @override
  TextEditingValue formatEditUpdate(TextEditingValue ancien, TextEditingValue nouveau) {
    final texte = nouveau.text.replaceAll(RegExp(r' {2,}'), ' ').replaceFirst(RegExp(r'^ +'), '');
    if (texte == nouveau.text) return nouveau;
    return TextEditingValue(text: texte, selection: TextSelection.collapsed(offset: texte.length));
  }
}

/// Plaque normalisée pendant la frappe : 12 caractères alphanumériques au plus.
class _Plaque extends TextInputFormatter {
  const _Plaque();

  @override
  TextEditingValue formatEditUpdate(TextEditingValue ancien, TextEditingValue nouveau) {
    var texte = Saisies.normaliserPlaque(nouveau.text);
    if (texte.length > 12) texte = texte.substring(0, 12);
    if (texte == nouveau.text) return nouveau;
    return TextEditingValue(text: texte, selection: TextSelection.collapsed(offset: texte.length));
  }
}
