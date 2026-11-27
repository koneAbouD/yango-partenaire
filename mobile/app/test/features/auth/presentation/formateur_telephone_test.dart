import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/auth/presentation/pages/connexion_page.dart';

void main() {
  String saisir(String texte) =>
      FormateurTelephone().formatEditUpdate(TextEditingValue.empty, TextEditingValue(text: texte)).text;

  test('10 chiffres au plus, affichés par paires', () {
    expect(saisir('0701020304'), '07 01 02 03 04');
    expect(saisir('070102030499'), '07 01 02 03 04');
    expect(saisir('07012'), '07 01 2');
  });

  test('lettres, signes et espaces refusés', () {
    expect(saisir('07a01-02.03 04'), '07 01 02 03 04');
    expect(saisir('abc'), '');
  });

  test('numéro collé avec l\'indicatif ramené aux 10 chiffres locaux', () {
    expect(saisir('+225 07 01 02 03 04'), '07 01 02 03 04');
    expect(saisir('002250701020304'), '07 01 02 03 04');
  });
}
