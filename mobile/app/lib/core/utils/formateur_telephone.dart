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

/// Les 10 chiffres locaux d'un numéro, avec ou sans indicatif ni espaces.
String chiffresTelephone(String telephone) {
  final chiffres = telephone.replaceAll(RegExp(r'\D'), '');
  return chiffres.length > FormateurTelephone.chiffres && chiffres.startsWith('225')
      ? chiffres.substring(3)
      : chiffres;
}

/// « +2250701020304 » → « 07 01 02 03 04 », comme le formateur de saisie.
String telephoneAffiche(String? telephone) {
  if (telephone == null) return '';
  final local = chiffresTelephone(telephone);
  return [for (var i = 0; i < local.length; i += 2) local.substring(i, i + 2 > local.length ? local.length : i + 2)]
      .join(' ');
}

/// « •••• 03 04 » : la fin du numéro suffit à le reconnaître. Accepte un numéro déjà masqué par le serveur.
String telephoneMasque(String telephone) {
  final chiffres = telephone.replaceAll(RegExp(r'\D'), '');
  if (chiffres.length < 4) return '••••';
  final fin = chiffres.substring(chiffres.length - 4);
  return '•••• ${fin.substring(0, 2)} ${fin.substring(2)}';
}
