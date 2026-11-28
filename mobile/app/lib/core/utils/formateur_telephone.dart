import 'package:flutter/services.dart';

/// Numéro ivoirien à 10 chiffres : tout autre caractère est refusé, la saisie s'arrête au dixième chiffre, un
/// numéro collé avec l'indicatif est ramené aux 10 chiffres locaux, et le numéro s'affiche par paires
/// (« 07 01 02 03 04 ») pour être relu d'un coup d'œil.
class FormateurTelephone extends TextInputFormatter {
  static const chiffres = 10;

  @override
  TextEditingValue formatEditUpdate(TextEditingValue ancien, TextEditingValue nouveau) {
    var numero = nouveau.text.replaceAll(RegExp(r'[^0-9]'), '');
    // Numéro collé avec l'indicatif (+225 ou 00225) : on garde les 10 chiffres locaux.
    if (numero.length > chiffres && numero.startsWith('00225')) numero = numero.substring(5);
    if (numero.length > chiffres && numero.startsWith('225')) numero = numero.substring(3);
    if (numero.length > chiffres) numero = numero.substring(0, chiffres);
    final paires = StringBuffer();
    for (var i = 0; i < numero.length; i++) {
      if (i > 0 && i.isEven) paires.write(' ');
      paires.write(numero[i]);
    }
    final texte = paires.toString();
    return TextEditingValue(
      text: texte,
      selection: TextSelection.collapsed(offset: texte.length),
    );
  }
}
