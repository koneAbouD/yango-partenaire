import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/cibles/cible.dart';
import 'package:partenaire/cibles/cible_chauffeur.dart';
import 'package:partenaire/cibles/cible_prospecteur.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/prospection/presentation/providers/prospection_providers.dart';

import 'features/prospection/presentation/prospection_pages_test.dart' show gains;
import 'helpers/faux_prospection.dart';
import 'helpers/support.dart';

/// Applications séparées des chauffeurs et des prospecteurs (ADR 0039).
void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  Session session(Set<String> roles) => Session.depuisJeton(jeton(roles, telephone: '+2250701020304'));

  Future<void> ouvrir(WidgetTester tester, Cible cible, Set<String> roles) async {
    final serveur = FauxServeur()
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation())
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains());
    await tester.pumpWidget(application(serveur, session(roles), cible: cible, surcharges: [
      brouillonRepositoryProvider.overrideWithValue(BrouillonsEnMemoire()),
      captureRepositoryProvider.overrideWithValue(FausseCapture()),
    ]));
    await tester.pumpAndSettle();
  }

  testWidgets('application chauffeur : ouvre le chauffeur, oriente les autres', (tester) async {
    await ouvrir(tester, cibleChauffeur, {'CHAUFFEUR'});
    expect(find.byKey(const Key('carte-vehicule'), skipOffstage: false), findsWidgets);

    for (final role in ['PROSPECTEUR', 'GESTIONNAIRE']) {
      await tester.pumpWidget(const SizedBox());
      await ouvrir(tester, cibleChauffeur, {role});
      expect(find.text(cibleChauffeur.messageSansAcces), findsOneWidget);
      expect(find.text('Changer de compte'), findsOneWidget);
    }
  });

  testWidgets('application prospecteur : ouvre le prospecteur, oriente les autres', (tester) async {
    await ouvrir(tester, cibleProspecteur, {'PROSPECTEUR'});
    expect(find.byKey(const Key('bouton-nouvelle-inscription')), findsOneWidget);

    await tester.pumpWidget(const SizedBox());
    await ouvrir(tester, cibleProspecteur, {'CHAUFFEUR'});
    expect(find.text(cibleProspecteur.messageSansAcces), findsOneWidget);
  });

  testWidgets('compte à deux rôles : chaque application ouvre son espace, sans lien vers l\'autre', (tester) async {
    await ouvrir(tester, cibleProspecteur, {'CHAUFFEUR', 'PROSPECTEUR'});
    expect(find.byKey(const Key('bouton-nouvelle-inscription')), findsOneWidget);
    await tester.tap(find.byKey(const Key('entete-menu')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('reglage-code')), findsOneWidget);
    expect(find.byKey(const Key('reglage-notifications')), findsNothing);
  });

  /// Un import de trop suffirait à remettre tout le code dans les deux APK.
  for (final (cible, interdits) in [
    ('chauffeur', ['espace_prospecteur', 'espace_gestion', 'coquille_gestion', 'nouvelle_inscription_page']),
    ('prospecteur', ['espace_chauffeur', 'espace_gestion', 'coquille_gestion', 'reparation_yango_page']),
  ]) {
    test('main_$cible n\'importe pas les pages des autres espaces', () {
      final vus = <String>{};
      void suivre(Uri fichier) {
        if (!vus.add(fichier.path)) return;
        for (final m in RegExp(r"^(?:import|export) '([^']+)'", multiLine: true)
            .allMatches(File.fromUri(fichier).readAsStringSync())) {
          final lien = m.group(1)!;
          lien.contains(':') ? vus.add(lien) : suivre(fichier.resolve(lien));
        }
      }

      suivre(File('lib/main_$cible.dart').absolute.uri);
      expect([for (final i in interdits) ...vus.where((v) => v.contains(i))], isEmpty);
    });
  }
}
