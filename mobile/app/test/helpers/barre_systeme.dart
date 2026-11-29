import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

/// Téléphone Android bord à bord, 780 de haut : barre d'état de 24 et barre de navigation du système en bas
/// (48 pour les trois boutons, 24 pour la barre de gestes). Rétabli à la fin du test. Largeur de 540 : la police
/// des tests (Ahem, un carré par glyphe) élargit les textes bien au-delà d'un vrai téléphone de 360.
const double hauteurEcran = 780;

void simulerBarreNavigation(WidgetTester tester, {double bas = 48}) {
  const ratio = 3.0;
  tester.view.devicePixelRatio = ratio;
  tester.view.physicalSize = const Size(540 * ratio, hauteurEcran * ratio);
  final marges = FakeViewPadding(top: 24 * ratio, bottom: bas * ratio);
  tester.view.padding = marges;
  tester.view.viewPadding = marges;
  addTearDown(tester.view.reset);
}

/// Le bas de l'élément trouvé reste au-dessus de la barre de navigation simulée.
void attendreAuDessusDeLaBarre(WidgetTester tester, Finder element, {double bas = 48}) {
  expect(element, findsOneWidget);
  expect(tester.getRect(element).bottom, lessThanOrEqualTo(hauteurEcran - bas),
      reason: '$element passe sous la barre de navigation du système');
}
