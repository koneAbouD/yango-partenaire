import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/core/theme/app_theme.dart';
import 'package:partenaire/features/reglages/presentation/pages/licences_page.dart';

void main() {
  testWidgets('licences : liste, recherche, puis texte complet', (tester) async {
    LicenseRegistry.reset();
    addTearDown(LicenseRegistry.reset);
    LicenseRegistry.addLicense(() => Stream.fromIterable(const [
          LicenseEntryWithLineBreaks(['zeta'],
              'Copyright Zeta\n\nPermission is hereby granted, free of charge, to any person.\n\nDernier paragraphe'),
          LicenseEntryWithLineBreaks(['alpha', 'zeta'], 'Apache License\n\nVersion 2.0'),
          LicenseEntryWithLineBreaks(['beta'], 'Texte particulier'),
        ]));
    tester.view.physicalSize = const Size(390, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(MaterialApp(theme: AppTheme.clair(), home: const LicencesPage()));
    await tester.pumpAndSettle();

    expect(find.textContaining('3 logiciels libres'), findsOneWidget);
    expect(find.text('Licence Apache 2.0'), findsOneWidget);
    expect(find.text('1 licence'), findsOneWidget);
    expect(find.text('2 licences · MIT, Apache 2.0'), findsOneWidget);
    expect(tester.getTopLeft(find.text('alpha')).dy, lessThan(tester.getTopLeft(find.text('zeta')).dy));

    await tester.enterText(find.byKey(const Key('recherche-licence')), 'inconnu');
    await tester.pumpAndSettle();
    expect(find.text('Aucun logiciel de ce nom.'), findsOneWidget);
    await tester.enterText(find.byKey(const Key('recherche-licence')), 'ZET');
    await tester.pumpAndSettle();
    expect(find.text('alpha'), findsNothing);

    await tester.tap(find.byKey(const Key('licence-zeta')));
    await tester.pumpAndSettle();
    expect(find.text('LICENCE 1 SUR 2'), findsOneWidget);
    expect(find.text('Dernier paragraphe'), findsOneWidget);
    await tester.tap(find.byKey(const Key('entete-retour')));
    await tester.pumpAndSettle();
    expect(find.text('Licences'), findsOneWidget);
  });
}
