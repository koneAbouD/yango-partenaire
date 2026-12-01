import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/screens/gestion/coquille_gestion.dart';

import '../helpers/support.dart';

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  for (final (largeur, menu) in [(1400.0, 'ouvert'), (1000.0, 'replié')]) {
    testWidgets('menu $menu : logo, « Partenaire » et titre de la page sur la même ligne', (tester) async {
      tester.view.physicalSize = Size(largeur, 800);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.reset);
      final serveur = FauxServeur()..reponses['GET /avances'] = (200, <Object>[]);
      await tester.pumpWidget(application(serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'})), backoffice: true));
      await tester.pumpAndSettle();

      final titre = tester.getCenter(find.text('Aujourd\'hui').last).dy;
      expect(titre, ligneTitreGestion);
      expect(tester.getCenter(find.byType(Image).first).dy, ligneTitreGestion);
      if (menu == 'ouvert') expect(tester.getCenter(find.text('Partenaire')).dy, ligneTitreGestion);
    });
  }
}
