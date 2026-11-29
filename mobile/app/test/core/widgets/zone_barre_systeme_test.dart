import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/theme/app_theme.dart';
import 'package:partenaire/core/widgets/zone_barre_systeme.dart';

import '../../helpers/barre_systeme.dart';

/// Page type : liste à marges explicites (qui ignore donc la barre système), bouton fixé en bas et bouton flottant.
Widget _page({required bool zone}) {
  final scaffold = Scaffold(
    floatingActionButton: FloatingActionButton(key: const Key('flottant'), onPressed: () {}, child: const Icon(Icons.add)),
    body: Column(children: [
      Expanded(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          children: [for (var i = 0; i < 40; i++) ListTile(key: Key('ligne-$i'), title: Text('Ligne $i'))],
        ),
      ),
      FilledButton(key: const Key('action-bas'), onPressed: () {}, child: const Text('Valider')),
    ]),
  );
  return MaterialApp(theme: AppTheme.clair(), home: zone ? ZoneBarreSysteme(child: scaffold) : scaffold);
}

void main() {
  for (final (libelle, bas) in [('trois boutons', 48.0), ('gestes', 24.0)]) {
    testWidgets('navigation par $libelle : bouton du bas, bouton flottant et fin de liste au-dessus de la barre',
        (tester) async {
      simulerBarreNavigation(tester, bas: bas);
      await tester.pumpWidget(_page(zone: true));

      attendreAuDessusDeLaBarre(tester, find.byKey(const Key('action-bas')), bas: bas);
      attendreAuDessusDeLaBarre(tester, find.byKey(const Key('flottant')), bas: bas);
      await tester.drag(find.byType(ListView), const Offset(0, -2000));
      await tester.pumpAndSettle();
      attendreAuDessusDeLaBarre(tester, find.byKey(const Key('ligne-39')), bas: bas);
      // La bande sous la barre système prend le fond de la page.
      expect(tester.widget<ColoredBox>(find.byKey(const Key('zone-barre-systeme'))).color,
          AppTheme.clair().scaffoldBackgroundColor);
    });
  }

  testWidgets('sans la zone, le bouton du bas passe sous la barre système (témoin)', (tester) async {
    simulerBarreNavigation(tester);
    await tester.pumpWidget(_page(zone: false));

    expect(tester.getRect(find.byKey(const Key('action-bas'))).bottom, greaterThan(hauteurEcran - 48));
  });

  testWidgets('clavier ouvert : pas de marge ajoutée à celle du clavier', (tester) async {
    simulerBarreNavigation(tester);
    // Clavier de 300 : Android ne compte plus la barre de navigation dans `padding`, seulement dans `viewPadding`.
    tester.view.viewInsets = const FakeViewPadding(bottom: 300 * 3);
    tester.view.padding = const FakeViewPadding(top: 24 * 3);
    await tester.pumpWidget(_page(zone: true));

    expect(tester.getRect(find.byKey(const Key('action-bas'))).bottom, hauteurEcran - 300);
  });

  testWidgets('barre de navigation transparente, sans voile, icônes selon le thème', (tester) async {
    simulerBarreNavigation(tester);
    await tester.pumpWidget(_page(zone: true));

    final region = tester.widget<AnnotatedRegion<SystemUiOverlayStyle>>(
        find.byWidgetPredicate((w) => w is AnnotatedRegion<SystemUiOverlayStyle>));
    expect(region.value.systemNavigationBarColor, Colors.transparent);
    expect(region.value.systemNavigationBarContrastEnforced, isFalse);
    expect(region.value.systemNavigationBarIconBrightness, Brightness.dark);
    expect(ZoneBarreSysteme.styleBarreNavigation(Brightness.dark).systemNavigationBarIconBrightness, Brightness.light);
  });
}
