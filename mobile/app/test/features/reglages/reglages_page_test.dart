import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/cibles/cible.dart';
import 'package:partenaire/cibles/cible_complete.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/auth/presentation/providers/auth_controller.dart';
import 'package:partenaire/features/auth/presentation/providers/etat_auth.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../helpers/support.dart';

const _empreinte = BiometricAvailability(
  disponible: true,
  kind: BiometricKind.empreinte,
  libelle: 'empreinte digitale',
);

/// Appareil avec une empreinte enrôlée : la biométrie se propose et s'active.
class _AuthAvecEmpreinte extends AuthControleurFixe {
  _AuthAvecEmpreinte(super.initial, {this.aProposer = false});

  final bool aProposer;
  bool active = false;
  bool proposee = false;
  int activations = 0;

  @override
  Future<BiometricAvailability?> biometrieAProposer() async => aProposer && !proposee ? _empreinte : null;

  @override
  Future<void> biometrieProposee() async => proposee = true;

  @override
  Future<BiometricAvailability> disponibiliteBiometrie() async => _empreinte;

  @override
  Future<bool> biometrieActive() async => active;

  @override
  Future<String?> activerBiometrie() async {
    activations++;
    active = true;
    return null;
  }

  @override
  Future<void> desactiverBiometrie() async => active = false;
}

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final chauffeur = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));

  late ProviderContainer conteneur;
  late _AuthAvecEmpreinte auth;

  Widget appli(FauxServeur serveur, {bool aProposer = false}) {
    auth = _AuthAvecEmpreinte(Connecte(chauffeur), aProposer: aProposer);
    conteneur = ProviderContainer(
      overrides: [
        configProvider.overrideWithValue(Config.mobile()),
        cibleProvider.overrideWithValue(cibleComplete),
        authControllerProvider.overrideWith(() => auth),
        dioProvider.overrideWithValue(dioSimule(serveur)),
        dioPublicProvider.overrideWithValue(dioSimule(serveur)),
      ],
    );
    return UncontrolledProviderScope(container: conteneur, child: const ApplicationPartenaire());
  }

  FauxServeur serveurChauffeur() => FauxServeur()..reponses['GET /chauffeurs/moi/situation'] = (200, situation());

  testWidgets('réglages : profil, code, biométrie activable, mot de passe, déconnexion confirmée', (tester) async {
    // Surface haute : toute la page tient, bouton de déconnexion compris.
    tester.view.physicalSize = const Size(800, 1400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(appli(serveurChauffeur()));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('entete-menu')));
    await tester.pumpAndSettle();

    expect(find.text('Réglages'), findsOneWidget);
    expect(find.text('+225 07 01 02 03 04'), findsOneWidget);
    expect(find.text('Chauffeur'), findsOneWidget);
    expect(find.byKey(const Key('reglage-code')), findsOneWidget);
    expect(find.byKey(const Key('reglage-notifications')), findsOneWidget);
    expect(find.byKey(const Key('reglage-mot-de-passe')), findsNothing);
    expect(find.text('Ouvrir avec l\'empreinte digitale'), findsOneWidget);

    await tester.tap(find.byKey(const Key('reglage-biometrie')));
    await tester.pumpAndSettle();
    expect(auth.active, isTrue);
    expect(find.text('Déverrouillage biométrique activé.'), findsOneWidget);
    await tester.pump(const Duration(seconds: 5));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('reglages-deconnexion')));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Se déconnecter'));
    await tester.pumpAndSettle();
    expect(conteneur.read(authControllerProvider), isA<Verrouille>());
    expect(find.textContaining('saisissez votre code'), findsOneWidget);
  });

  testWidgets('réglages : les notifications s\'ouvrent depuis le menu', (tester) async {
    final serveur = serveurChauffeur()..reponses['GET /notifications'] = (200, <Object>[]);
    await tester.pumpWidget(appli(serveur));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('entete-menu')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('reglage-notifications')));
    await tester.pumpAndSettle();

    expect(find.text('Notifications'), findsWidgets);
    expect(serveur.requetes.where((r) => r.path == '/notifications'), isNotEmpty);
  });

  testWidgets('accueil : la biométrie est proposée une seule fois, puis activée', (tester) async {
    await tester.pumpWidget(appli(serveurChauffeur(), aProposer: true));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('proposition-biometrie')), findsOneWidget);
    expect(find.text('Utiliser l\'empreinte digitale ?'), findsOneWidget);
    expect(auth.proposee, isTrue);
    await tester.tap(find.byKey(const Key('activer-biometrie')));
    await tester.pumpAndSettle();

    expect(auth.activations, 1);
    expect(find.text('Empreinte digitale activé pour déverrouiller l\'application.'), findsOneWidget);
    expect(find.text('Bonjour Awa KONÉ'), findsOneWidget);
  });

  testWidgets('accueil : « Plus tard » n\'active rien', (tester) async {
    await tester.pumpWidget(appli(serveurChauffeur(), aProposer: true));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Plus tard'));
    await tester.pumpAndSettle();

    expect(auth.activations, 0);
    expect(find.byKey(const Key('proposition-biometrie')), findsNothing);
  });
}
