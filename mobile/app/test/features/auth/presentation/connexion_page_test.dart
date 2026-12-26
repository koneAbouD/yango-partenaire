import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/cibles/cible.dart';
import 'package:partenaire/cibles/cible_backoffice.dart';
import 'package:partenaire/cibles/cible_complete.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/presentation/pages/verrou_page.dart';
import 'package:partenaire/features/auth/presentation/providers/auth_controller.dart';
import 'package:partenaire/features/auth/presentation/providers/etat_auth.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../helpers/support.dart';

/// Pas de biométrie en test (le greffon `local_auth` n'est pas chargé).
class _SansBiometrie extends BiometricService {
  @override
  Future<BiometricAvailability> availability() async => BiometricAvailability.indisponible;
}

/// Empreinte enrôlée, toujours acceptée ; compte les invites du système.
class _Empreinte extends BiometricService {
  int invites = 0;

  @override
  Future<BiometricAvailability> availability() async =>
      const BiometricAvailability(disponible: true, kind: BiometricKind.empreinte, libelle: 'empreinte digitale');

  @override
  Future<BiometricOutcome> authenticate({required String raison}) async {
    invites++;
    return const BiometricAccepted();
  }
}

Map<String, Object?> _jetons(String acces) =>
    {'jetonAcces': acces, 'jetonRafraichissement': 'rafraichissement-1', 'expireDans': 300};

void main() {
  setUpAll(() => initializeDateFormatting('fr'));
  setUp(() => FlutterSecureStorage.setMockInitialValues({}));

  late FauxServeur serveur;
  late ProviderContainer conteneur;

  Widget appli({bool backoffice = false, BiometricService? biometrie}) {
    conteneur = ProviderContainer(overrides: [
      configProvider.overrideWithValue(backoffice ? Config.backoffice(Uri.parse('http://localhost/')) : Config.mobile()),
      cibleProvider.overrideWithValue(backoffice ? cibleBackoffice : cibleComplete),
      dioPublicProvider.overrideWithValue(dioSimule(serveur)),
      pinServiceProvider.overrideWithValue(PinService(PinStore(InMemoryKeyValueStore()), iterations: 1000)),
      biometricServiceProvider.overrideWithValue(biometrie ?? _SansBiometrie()),
    ]);
    // Vrai `dioProvider` (avec son intercepteur de jeton), réponses simulées : sans cela un cycle entre la
    // session et le client connecté passait inaperçu (CircularDependencyError, « Serveur injoignable »).
    conteneur.read(dioProvider).httpClientAdapter = serveur;
    return UncontrolledProviderScope(container: conteneur, child: const ApplicationPartenaire());
  }

  /// Ferme la session (minuteries de rafraîchissement et d'inactivité) avant la fin du test.
  Future<void> terminer(WidgetTester tester) async {
    await tester.pumpWidget(const SizedBox());
    conteneur.dispose();
  }

  /// Le coffre dérive la clé du code hors de l'horloge simulée (PBKDF2) : on laisse du temps réel s'écouler.
  Future<void> saisirCode(WidgetTester tester, String code) async {
    for (final chiffre in code.split('')) {
      await tester.tap(find.text(chiffre).last);
      await tester.pump();
    }
    for (var i = 0; i < 20; i++) {
      await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
      await tester.pump(const Duration(milliseconds: 100));
    }
  }

  testWidgets('chauffeur : numéro vérifié, création et confirmation du code, verrouillage puis réouverture',
      (tester) async {
    final acces = jeton({'CHAUFFEUR'}, telephone: '+2250701020304');
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (200, _jetons(acces))
      ..reponses['POST /auth/rafraichissement'] = (200, _jetons(acces))
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation());

    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '07 01 02 03 04');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await tester.pumpAndSettle();

    final corps = serveur.requetes.firstWhere((r) => r.path == '/auth').data as Map;
    expect(corps['telephone'], '0701020304');
    // Identifiant d'appareil tiré au sort et conservé : le backend reconnaît un téléphone déjà validé.
    expect(corps['appareilId'], isA<String>().having((a) => a.length, 'longueur', 32));
    expect(serveur.requetes.where((r) => r.path.startsWith('/auth/otp')), isEmpty);
    expect(conteneur.read(authControllerProvider), isA<ChoixCode>());
    expect(find.text('Bienvenue Awa KONÉ'), findsOneWidget);

    await saisirCode(tester, '27184');
    expect(find.text('Confirmez votre code'), findsOneWidget);
    await saisirCode(tester, '27184');

    expect(conteneur.read(authControllerProvider), isA<Connecte>());
    expect(find.text('Bonjour Awa KONÉ'), findsOneWidget);
    expect(serveur.requetes.firstWhere((r) => r.path == '/chauffeurs/moi/situation').headers['Authorization'],
        'Bearer $acces');

    await conteneur.read(authControllerProvider.notifier).verrouiller();
    await tester.pumpAndSettle();
    expect(find.text('Saisissez votre code d\'accès'), findsOneWidget);

    await saisirCode(tester, '11111');
    expect(find.textContaining('Code incorrect. 4 essais restants'), findsOneWidget);
    await saisirCode(tester, '27184');

    expect(conteneur.read(authControllerProvider), isA<Connecte>());
    expect(serveur.requetes.where((r) => r.path == '/auth/rafraichissement'), hasLength(1));
    await terminer(tester);
  });

  testWidgets('déconnexion : des réglages au code, puis du code au numéro', (tester) async {
    tester.view.physicalSize = const Size(800, 1400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final acces = jeton({'CHAUFFEUR'}, telephone: '+2250701020304');
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (200, _jetons(acces))
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation());
    final empreinte = _Empreinte();
    await tester.pumpWidget(appli(biometrie: empreinte));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0701020304');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await tester.pumpAndSettle();
    await saisirCode(tester, '27184');
    await saisirCode(tester, '27184');
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('activer-biometrie')));
    await tester.pumpAndSettle();
    expect(empreinte.invites, 1);
    await tester.pump(const Duration(seconds: 5));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('entete-menu')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('reglages-deconnexion')));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Se déconnecter'));
    await tester.pumpAndSettle();
    expect(find.byType(VerrouPage), findsOneWidget);
    expect(find.byKey(const Key('champ-telephone-connexion')), findsNothing);
    expect(empreinte.invites, 1, reason: 'la biométrie ne rouvre pas la session d\'elle-même');

    await tester.tap(find.byTooltip('Se déconnecter'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Se déconnecter'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('champ-telephone-connexion')), findsOneWidget);
    expect(conteneur.read(authControllerProvider), isA<NonConnecte>());
    await terminer(tester);
  });

  testWidgets('compte ouvert sur un autre téléphone : l\'ancien revient à la saisie du numéro (ADR 0042)', (tester) async {
    final acces = jeton({'CHAUFFEUR'}, telephone: '+2250701020304');
    const message = 'Votre compte a été ouvert sur un autre téléphone.';
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (200, _jetons(acces))
      ..reponses['GET /chauffeurs/moi/situation'] = (401, {'code': 'TELEPHONE_REMPLACE', 'detail': message});
    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0701020304');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await tester.pumpAndSettle();
    await saisirCode(tester, '27184');
    await saisirCode(tester, '27184');
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('champ-telephone-connexion')), findsOneWidget);
    expect(find.text(message), findsOneWidget);
    await terminer(tester);
  });

  testWidgets('numéro sans chauffeur ni prospecteur actif : message du backend, pas de code d\'accès', (tester) async {
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (401,
          {'code': 'COMPTE_INCONNU', 'detail': 'Aucun chauffeur ni prospecteur actif n\'est associé à ce numéro.'});

    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    // Au-delà de 10 chiffres, la saisie s'arrête ; le numéro s'affiche par paires.
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0799999999123');
    expect(find.text('07 99 99 99 99'), findsOneWidget);
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await tester.pumpAndSettle();

    expect(find.text('Aucun chauffeur ni prospecteur actif n\'est associé à ce numéro.'), findsOneWidget);
    expect(conteneur.read(authControllerProvider), isA<NonConnecte>());
    await terminer(tester);
  });

  testWidgets('prospecteur : même connexion par numéro, puis choix du code d\'accès', (tester) async {
    final acces = jeton({'PROSPECTEUR'}, telephone: '+2250501020304');
    serveur = FauxServeur()..reponses['POST /auth'] = (200, _jetons(acces));

    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0501020304');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await tester.pumpAndSettle();

    final corps = serveur.requetes.firstWhere((r) => r.path == '/auth').data as Map;
    expect(corps['telephone'], '0501020304');
    // Identifiant d'appareil tiré au sort et conservé : le backend reconnaît un téléphone déjà validé.
    expect(corps['appareilId'], isA<String>().having((a) => a.length, 'longueur', 32));
    expect(conteneur.read(authControllerProvider), isA<ChoixCode>());
    await terminer(tester);
  });

  Map<String, Object?> demande() => {
        'demandeId': 'd1', 'jetonSuivi': 'secret-1', 'valideur': 'PROSPECTEUR', 'nomValideur': 'Inza Bamba',
        'expireLe': DateTime.now().add(const Duration(minutes: 15)).toUtc().toIso8601String(),
      };

  /// L'écran d'attente s'anime et interroge le backend en continu : on avance le temps pas à pas.
  Future<void> avancer(WidgetTester tester, Duration duree) async {
    for (var t = Duration.zero; t < duree; t += const Duration(milliseconds: 500)) {
      await tester.pump(const Duration(milliseconds: 500));
    }
  }

  testWidgets('nouveau téléphone : attente de validation par le prospecteur, puis choix du code', (tester) async {
    final acces = jeton({'CHAUFFEUR'}, telephone: '+2250701020304');
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (202, demande())
      ..reponses['POST /auth/demandes/d1/suivi'] = (202, {...demande(), 'jetonSuivi': null});

    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0701020304');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await avancer(tester, const Duration(seconds: 1));

    expect(find.text('Validation de ce téléphone'), findsOneWidget);
    expect(find.textContaining('Inza Bamba, qui vous a inscrit,'), findsOneWidget);
    expect(conteneur.read(authControllerProvider), isA<NonConnecte>());

    await avancer(tester, const Duration(seconds: 5));
    final suivi = serveur.requetes.lastWhere((r) => r.path == '/auth/demandes/d1/suivi');
    // Le jeton de suivi reçu à la création est réutilisé, même si le suivi ne le renvoie pas.
    expect(suivi.data, {'jetonSuivi': 'secret-1'});

    serveur.reponses['POST /auth/demandes/d1/suivi'] = (200, _jetons(acces));
    await avancer(tester, const Duration(seconds: 5));
    expect(conteneur.read(authControllerProvider), isA<ChoixCode>());
    await terminer(tester);
  });

  testWidgets('nouveau téléphone : connexion refusée, le motif est affiché', (tester) async {
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (202, {...demande(), 'valideur': 'GESTION', 'nomValideur': null})
      ..reponses['POST /auth/demandes/d1/suivi'] =
          (401, {'code': 'CONNEXION_REFUSEE', 'detail': 'Votre connexion sur ce téléphone a été refusée.'});

    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0701020304');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await avancer(tester, const Duration(seconds: 1));
    expect(find.textContaining('un gestionnaire doit confirmer'), findsOneWidget);

    await avancer(tester, const Duration(seconds: 5));
    expect(find.text('Connexion non validée'), findsOneWidget);
    expect(find.text('Votre connexion sur ce téléphone a été refusée.'), findsOneWidget);
    await terminer(tester);
  });

  testWidgets('code oublié : demande envoyée sans repasser par le numéro, refus, renvoi, puis choix du nouveau code',
      (tester) async {
    tester.view.physicalSize = const Size(800, 1400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final acces = jeton({'CHAUFFEUR'}, telephone: '+2250701020304', identifiant: '2250701020304');
    serveur = FauxServeur()
      ..reponses['POST /auth'] = (200, _jetons(acces))
      ..reponses['GET /chauffeurs/moi/situation'] = (200, situation());
    await tester.pumpWidget(appli());
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-telephone-connexion')), '0701020304');
    await tester.tap(find.byKey(const Key('bouton-continuer')));
    await tester.pumpAndSettle();
    await saisirCode(tester, '27184');
    await saisirCode(tester, '27184');
    await conteneur.read(authControllerProvider.notifier).verrouiller();
    await tester.pumpAndSettle();

    Map<String, Object?> demandeCode(String id) =>
        {...demande(), 'demandeId': id, 'valideur': 'GESTION', 'nomValideur': null, 'motif': 'CODE_OUBLIE'};
    serveur
      ..reponses['POST /auth'] = (202, demandeCode('d1'))
      ..reponses['POST /auth/demandes/d1/suivi'] =
          (401, {'code': 'CONNEXION_REFUSEE', 'detail': 'Votre demande de nouveau code a été refusée.'});
    await tester.tap(find.byKey(const Key('code-oublie')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('confirmer-code-oublie')));
    await avancer(tester, const Duration(seconds: 2));

    expect(find.text('Demande de nouveau code'), findsOneWidget);
    expect(find.byKey(const Key('champ-telephone-connexion')), findsNothing);
    final corps = serveur.requetes.lastWhere((r) => r.path == '/auth').data as Map;
    expect((corps['telephone'], corps['codeOublie']), ('0701020304', true));

    await avancer(tester, const Duration(seconds: 5));
    expect(find.text('Votre demande de nouveau code a été refusée.'), findsOneWidget);

    serveur
      ..reponses['POST /auth'] = (202, demandeCode('d2'))
      ..reponses['POST /auth/demandes/d2/suivi'] = (200, _jetons(acces));
    await tester.tap(find.byKey(const Key('bouton-renvoyer-demande')));
    await avancer(tester, const Duration(seconds: 2));
    expect(find.text('En attente de validation…'), findsOneWidget);
    await avancer(tester, const Duration(seconds: 5));
    expect(conteneur.read(authControllerProvider), isA<ChoixCode>());
    expect(find.text('Bienvenue Awa KONÉ'), findsOneWidget);
    await terminer(tester);
  });

  testWidgets('back-office : identifiant et mot de passe, sans code d\'accès', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    serveur = FauxServeur()
      ..reponses['POST /auth/connexion'] = (200, _jetons(jeton({'GESTIONNAIRE'})))
      ..reponses['GET /avances'] = (200, <Object>[]);

    await tester.pumpWidget(appli(backoffice: true));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('champ-telephone-connexion')), findsNothing);

    await tester.enterText(find.byKey(const Key('champ-identifiant')), 'gestionnaire.a');
    await tester.enterText(find.byKey(const Key('champ-mot-de-passe')), 'MotDePasse-1');
    await tester.tap(find.byKey(const Key('bouton-connexion')));
    await tester.pumpAndSettle();

    expect(serveur.requetes.firstWhere((r) => r.path == '/auth/connexion').data,
        {'identifiant': 'gestionnaire.a', 'motDePasse': 'MotDePasse-1'});
    expect(conteneur.read(authControllerProvider), isA<Connecte>());
    expect(find.text('Aujourd\'hui'), findsWidgets);
    await terminer(tester);
  });

  testWidgets('identifiants refusés : message du backend', (tester) async {
    serveur = FauxServeur()
      ..reponses['POST /auth/connexion'] =
          (401, {'code': 'IDENTIFIANTS_INVALIDES', 'detail': 'Identifiant ou mot de passe incorrect'});

    await tester.pumpWidget(appli(backoffice: true));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-identifiant')), 'inconnu');
    await tester.enterText(find.byKey(const Key('champ-mot-de-passe')), 'faux');
    await tester.tap(find.byKey(const Key('bouton-connexion')));
    await tester.pumpAndSettle();

    expect(find.text('Identifiant ou mot de passe incorrect'), findsOneWidget);
    await terminer(tester);
  });
}
