import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/utils/saisies.dart';

String taper(List<TextInputFormatter> filtres, String texte) => filtres
    .fold(TextEditingValue(text: texte), (valeur, f) => f.formatEditUpdate(TextEditingValue.empty, valeur))
    .text;

void main() {
  test('plaques : normalisées pendant la frappe, formats ivoiriens seulement', () {
    expect(taper(Saisies.plaque, 'ab-123-ab-01'), 'AB123AB01');
    expect(taper(Saisies.plaque, '123456 WW CI 01'), '123456WWCI01');
    expect(Saisies.validerPlaque('AB-123-AB-01'), isNull);
    expect(Saisies.validerPlaque('123456WWCI01'), isNull);
    expect(Saisies.validerPlaque('1234 AB 01'), isNull);
    expect(Saisies.validerPlaque('ABCDEF'), Saisies.messagePlaque);
    expect(Saisies.validerPlaque('AB-1234-AB-01'), Saisies.messagePlaque);
    expect(Saisies.validerPlaque(''), 'Obligatoire');
  });

  test('noms : lettres, tirets et apostrophes ; chiffres et symboles refusés à la frappe', () {
    expect(taper(Saisies.nom, "N'Guessan2 <b>"), "N'Guessan b");
    expect(taper(Saisies.nom, 'Awa   Koné'), 'Awa Koné');
    expect(Saisies.validerNom('Kouassi-Yao'), isNull);
    expect(Saisies.validerNom('-Awa'), isNotNull);
    expect(Saisies.validerNom('  '), 'Obligatoire');
  });

  test('documents, montants et textes libres', () {
    expect(taper(Saisies.document, 'ci 0045-2231 ; drop'), 'CI 0045-2231 DROP');
    expect(Saisies.validerDocument('12'), isNotNull);
    expect(Saisies.validerDocument('', obligatoire: false), isNull);
    expect(taper(Saisies.montant, '12a34.5'), '12345');
    expect(Saisies.validerMontant('0'), isNotNull);
    expect(Saisies.validerMontant('99999999'), 'Montant trop élevé');
    expect(taper(Saisies.texteLibre, 'Photo <script> floue​'), 'Photo script floue');
    expect(Saisies.nettoyer('  a   b  '), 'a b');
  });
}
