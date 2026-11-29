import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/auth/domain/entities/nom_salutation.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

String _jeton(Map<String, dynamic> charge) =>
    'e30.${base64Url.encode(utf8.encode(jsonEncode(charge))).replaceAll('=', '')}.sig';

void main() {
  test('garde le premier prénom puis le nom', () {
    expect(nomSalutation(prenom: 'Abou  Dramane', nom: 'Koné'), 'Abou Koné');
    expect(nomSalutation(prenom: 'Awa', nom: 'Traoré'), 'Awa Traoré');
  });

  test('se contente de ce qui est connu', () {
    expect(nomSalutation(prenom: 'Awa', nom: null), 'Awa');
    expect(nomSalutation(prenom: ' ', nom: 'Traoré'), 'Traoré');
    expect(nomSalutation(prenom: null, nom: ''), isNull);
  });

  test('la session lit given_name et family_name du jeton', () {
    final jeton = _jeton({'given_name': 'Abou Dramane', 'family_name': 'Koné', 'name': 'Abou Dramane Koné'});
    expect(Session.depuisJeton(jeton).salutation, 'Abou Koné');
    expect(Session.salutationDuJeton(jeton), 'Abou Koné');
    expect(Session.depuisJeton(_jeton({'preferred_username': '2250700000000'})).salutation, isNull);
  });
}
