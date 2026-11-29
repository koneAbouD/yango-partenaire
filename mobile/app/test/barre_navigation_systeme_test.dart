import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import 'features/prospection/presentation/prospection_pages_test.dart' show applicationProspection, gains;
import 'helpers/barre_systeme.dart';
import 'helpers/faux_prospection.dart';
import 'helpers/support.dart';

/// Écrans mobiles sur un téléphone bord à bord : actions du bas, boutons flottants et fins de listes restent
/// au-dessus de la barre de navigation du système (`ZoneBarreSysteme`, posée par le routeur).
void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));
  final prospecteur = Session.depuisJeton(jeton({'PROSPECTEUR'}, telephone: '+2250711111111'));

  /// Fait défiler la liste principale jusqu'au bout.
  Future<void> allerEnBas(WidgetTester tester) async {
    await tester.drag(find.byType(Scrollable).first, const Offset(0, -5000));
    await tester.pumpAndSettle();
  }

  /// La page entière (son `Scaffold`) s'arrête au-dessus de la barre.
  void pageAuDessus(WidgetTester tester, {double bas = 48}) =>
      attendreAuDessusDeLaBarre(tester, find.byType(Scaffold).last, bas: bas);

  for (final (libelle, bas) in [('trois boutons', 48.0), ('gestes', 24.0)]) {
    testWidgets('connexion ($libelle) : bouton Continuer au-dessus de la barre', (tester) async {
      simulerBarreNavigation(tester, bas: bas);
      await tester.pumpWidget(application(FauxServeur(), null));
      await tester.pumpAndSettle();

      pageAuDessus(tester, bas: bas);
      await tester.ensureVisible(find.byKey(const Key('bouton-continuer')));
      attendreAuDessusDeLaBarre(tester, find.byKey(const Key('bouton-continuer')), bas: bas);
    });
  }

  testWidgets('accueil chauffeur : fin de la liste (véhicule) au-dessus de la barre', (tester) async {
    simulerBarreNavigation(tester);
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();

    pageAuDessus(tester);
    await allerEnBas(tester);
    attendreAuDessusDeLaBarre(tester, find.byKey(const Key('carte-vehicule')));
  });

  testWidgets('réglages : déconnexion, en fin de liste, au-dessus de la barre', (tester) async {
    simulerBarreNavigation(tester);
    final serveur = FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());
    await tester.pumpWidget(application(serveur, chauffeur));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('entete-menu')));
    await tester.pumpAndSettle();

    pageAuDessus(tester);
    await allerEnBas(tester);
    attendreAuDessusDeLaBarre(tester, find.byKey(const Key('reglages-deconnexion')));
  });

  testWidgets('accueil prospecteur : bouton flottant « nouvelle inscription » au-dessus de la barre', (tester) async {
    simulerBarreNavigation(tester);
    final serveur = FauxServeur()..reponses['GET /prospecteurs/me/gains'] = (200, gains());
    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();

    pageAuDessus(tester);
    attendreAuDessusDeLaBarre(tester, find.byKey(const Key('bouton-nouvelle-inscription')));
  });

  testWidgets('nouvelle inscription : boutons d\'enregistrement fixés en bas, au-dessus de la barre', (tester) async {
    simulerBarreNavigation(tester);
    final serveur = FauxServeur()..reponses['GET /prospecteurs/me/gains'] = (200, gains());
    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouvelle-inscription')));
    await tester.pumpAndSettle();

    pageAuDessus(tester);
    attendreAuDessusDeLaBarre(tester, find.byKey(const Key('bouton-enregistrer-envoyer')));
    attendreAuDessusDeLaBarre(tester, find.byKey(const Key('bouton-enregistrer-hors-ligne')));
  });

  testWidgets('back-office web : pages sans enveloppe de barre système', (tester) async {
    await tester.pumpWidget(application(FauxServeur(), null, backoffice: true));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('bouton-connexion')), findsOneWidget);
    expect(find.byKey(const Key('zone-barre-systeme')), findsNothing);
  });
}
