import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/cibles/cible.dart';
import 'package:partenaire/cibles/cible_backoffice.dart';
import 'package:partenaire/cibles/cible_complete.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/prospection/presentation/providers/prospection_providers.dart';

import '../../../helpers/faux_prospection.dart';
import '../../../helpers/support.dart';

Widget applicationProspection(FauxServeur serveur, Session session, BrouillonsEnMemoire local,
        {bool backoffice = false}) =>
    ProviderScope(
      overrides: [
        configProvider.overrideWithValue(Config.mobile()),
        cibleProvider.overrideWithValue(backoffice ? cibleBackoffice : cibleComplete),
        authFixe(session),
        dioProvider.overrideWithValue(dioSimule(serveur)),
        brouillonRepositoryProvider.overrideWithValue(local),
        captureRepositoryProvider.overrideWithValue(FausseCapture()),
      ],
      child: const ApplicationPartenaire(),
    );

Map<String, Object?> gains({int estimation = 4000}) => {
      'inscrits': 3, 'enValidation': 1, 'crees': 2, 'actives': 1, 'retenus': 0, 'activationsDuMois': 1,
      'majorationPalier': 0, 'prochainPalierA': 11, 'estimationDuMois': estimation, 'releves': <Object>[],
      'pipeline': [
        {
          'inscription': inscriptionJson('i1', 'CREEE')..['chauffeurId'] = 'c1',
          'coursesFenetreActivation': 4, 'seuilActivation': 10, 'coursesFenetreRetention': 4, 'seuilRetention': 60,
          'active': false, 'retenu': false,
        },
      ],
    };

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  final prospecteur = Session.depuisJeton(jeton({'PROSPECTEUR'}, telephone: '+2250711111111'));

  testWidgets('tableau de bord : estimation, pipeline et envoi des brouillons', (tester) async {
    final local = BrouillonsEnMemoire()..brouillons['b1'] = brouillonTest();
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['POST /prospects'] = (201, inscriptionJson('b1', 'SOUMISE'))
      ..reponses['POST /prospects/b1/documents'] = (200, {'id': 'd'});

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, local));
    await tester.pumpAndSettle();

    // Même en-tête que l'accueil chauffeur : bouton menu à gauche, sans titre.
    expect(find.byIcon(Icons.menu_rounded), findsOneWidget);
    expect(find.text('Mes inscriptions'), findsNothing);
    expect(find.text('4 000 FCFA'), findsOneWidget);
    expect(find.text('4 / 10 courses'), findsOneWidget);
    expect(find.text('1 dossier(s) à envoyer'), findsOneWidget);

    await tester.tap(find.byKey(const Key('bouton-envoyer-brouillons')));
    await tester.pumpAndSettle();

    expect(local.brouillons, isEmpty);
    expect(find.text('1 dossier(s) envoyé(s)'), findsOneWidget);
  });

  testWidgets('inscription : photos obligatoires puis enregistrement et envoi', (tester) async {
    tester.view.physicalSize = const Size(800, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final local = BrouillonsEnMemoire();
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains(estimation: 0))
      ..reponses['POST /prospects'] = (201, inscriptionJson('x', 'SOUMISE'));

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, local));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouvelle-inscription')));
    await tester.pumpAndSettle();

    await tester.enterText(find.byKey(const Key('champ-prenom')), 'Awa');
    await tester.enterText(find.byKey(const Key('champ-nom')), 'Koné');
    await tester.enterText(find.byKey(const Key('champ-telephone')), '0701020304');
    await tester.enterText(find.byKey(const Key('champ-permis')), 'CI 1');
    for (final cle in ['date-delivrance', 'date-expiration']) {
      await tester.tap(find.byKey(Key(cle)));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('fermer-selecteur-date')));
      await tester.pumpAndSettle();
    }

    await tester.tap(find.byKey(const Key('bouton-enregistrer-envoyer')));
    await tester.pump();
    expect(find.textContaining('Photos manquantes'), findsOneWidget);

    // Le permis sert de pièce d'identité : sa photo est la seule exigée (ADR 0019).
    expect(find.byKey(const Key('photo-PIECE_IDENTITE')), findsNothing);
    expect(find.byKey(const Key('photo-VEHICULE')), findsNothing);
    await tester.tap(find.descendant(of: find.byKey(const Key('photo-PERMIS')), matching: find.text('Prendre')));
    await tester.pumpAndSettle();
    serveur.reponses['POST /prospects/${local.fichiers.keys.first.split('/')[2]}/documents'] = (200, {'id': 'd'});
    await tester.tap(find.byKey(const Key('bouton-enregistrer-envoyer')));
    await tester.pumpAndSettle();

    final post = serveur.requetes.firstWhere((r) => r.method == 'POST' && r.path == '/prospects');
    expect((post.data as Map)['telephone'], '0701020304');
    expect((post.data as Map)['appareilId'], 'appareil-test');
    expect((post.data as Map).containsKey('numeroPiece'), isFalse);
    expect((post.data as Map).containsKey('vehicule'), isFalse);
    expect(serveur.requetes.where((r) => r.path.endsWith('/documents')), hasLength(1));
    expect(local.brouillons, isEmpty);
  });

  testWidgets('inscription : plus d\'étape véhicule dans le formulaire', (tester) async {
    tester.view.physicalSize = const Size(800, 3200);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()..reponses['GET /prospecteurs/me/gains'] = (200, gains(estimation: 0));

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouvelle-inscription')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('interrupteur-vehicule')), findsNothing);
    expect(find.text('Véhicule du chauffeur'), findsNothing);
  });

  testWidgets('profil chauffeur : le prospecteur affecte un véhicule du parc par sa plaque', (tester) async {
    tester.view.physicalSize = const Size(800, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    Map<String, Object?> profil({Map<String, Object?>? vehicule}) => {
          'inscription': inscriptionJson('i1', 'CREEE')..['chauffeurId'] = 'c1',
          'profilCree': true,
          'niveau': 'BRONZE',
          'workStatusYango': 'working',
          'vehicule': vehicule,
        };
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['GET /prospecteurs/me/chauffeurs/i1'] = (200, profil())
      ..reponses['PUT /prospecteurs/me/chauffeurs/i1/vehicule'] =
          (200, {'immatriculation': 'AB123CD01', 'marque': 'Toyota', 'modele': 'Yaris'});

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('chauffeur-i1')));
    await tester.pumpAndSettle();
    expect(find.text('Aucun véhicule lié'), findsOneWidget);
    expect(find.text('Niveau Bronze'), findsOneWidget);

    await tester.tap(find.byKey(const Key('bouton-affecter-vehicule')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('champ-plaque-affectation')), 'ab-123-cd-01');
    serveur.reponses['GET /prospecteurs/me/chauffeurs/i1'] =
        (200, profil(vehicule: {'immatriculation': 'AB123CD01', 'marque': 'Toyota', 'modele': 'Yaris'}));
    await tester.tap(find.byKey(const Key('bouton-confirmer-affectation')));
    await tester.pumpAndSettle();

    final put = serveur.requetes.firstWhere((r) => r.method == 'PUT');
    expect(put.data, {'immatriculation': 'AB123CD01'});
    expect(find.text('Véhicule affecté au chauffeur'), findsOneWidget);
    expect(find.text('Toyota Yaris'), findsOneWidget);
  });

  testWidgets('profil chauffeur : en-tête immédiat depuis la liste, détails en fondu après chargement', (tester) async {
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['GET /prospecteurs/me/chauffeurs/i1'] =
          (200, {'inscription': inscriptionJson('i1', 'CREEE')..['chauffeurId'] = 'c1', 'profilCree': true})
      ..delais['GET /prospecteurs/me/chauffeurs/i1'] = const Duration(seconds: 1);

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('chauffeur-i1')));
    await tester.pump(const Duration(milliseconds: 400));

    await tester.pump(const Duration(milliseconds: 100));
    // Pendant le chargement : l'en-tête est déjà là, la section véhicule est un squelette (pas de roue).
    expect(find.textContaining('Inscrit le'), findsOneWidget);
    expect(find.byKey(const ValueKey('squelette')), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);
    expect(find.text('Aucun véhicule lié'), findsNothing);

    await tester.pump(const Duration(seconds: 1));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('squelette')), findsNothing);
    expect(find.text('Aucun véhicule lié'), findsOneWidget);
  });

  testWidgets('profil chauffeur : un prospecteur non autorisé envoie une demande de véhicule', (tester) async {
    tester.view.physicalSize = const Size(800, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    Map<String, Object?> profil({Map<String, Object?>? demande}) => {
          'inscription': inscriptionJson('i1', 'CREEE')..['chauffeurId'] = 'c1',
          'profilCree': true,
          'niveau': 'BRONZE',
          'demandeVehicule': demande,
        };
    final serveur = FauxServeur()
      ..reponses['GET /prospecteurs/me/gains'] = (200, gains())
      ..reponses['GET /prospecteurs/me/chauffeurs/i1'] = (200, profil())
      ..reponses['POST /prospecteurs/me/chauffeurs/i1/vehicules'] =
          (201, {'immatriculation': 'JK789LM01', 'marque': 'Suzuki', 'modele': 'Dzire', 'enAttente': true});

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('chauffeur-i1')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouveau-vehicule-prospecteur')));
    await tester.pumpAndSettle();
    await choisirMarqueModele(tester, 'Suzuki', 'Dzire');
    await tester.enterText(find.byKey(const Key('vehicule-annee')), '2021');
    await tester.enterText(find.byKey(const Key('vehicule-plaque')), 'JK-789-LM-01');
    await tester.tap(find.byKey(const Key('vehicule-couleur-BLANC')));
    await tester.tap(find.text('Automatique'));
    serveur.reponses['GET /prospecteurs/me/chauffeurs/i1'] = (200, profil(demande: {
      'id': 'd1', 'immatriculation': 'JK789LM01', 'marque': 'Suzuki', 'modele': 'Dzire', 'annee': 2021,
      'couleur': 'BLANC', 'boite': 'AUTOMATIQUE', 'statut': 'EN_ATTENTE', 'creeLe': '2026-11-28T09:00:00Z',
    }));
    await tester.ensureVisible(find.byKey(const Key('bouton-confirmer-nouveau-vehicule')));
    await tester.tap(find.byKey(const Key('bouton-confirmer-nouveau-vehicule')));
    await tester.pumpAndSettle();

    expect(find.text('Demande envoyée : la gestion valide l\'ajout du véhicule'), findsOneWidget);
    expect(find.text('Demande en attente de la gestion'), findsOneWidget);
    expect(find.text('Suzuki Dzire · JK789LM01'), findsOneWidget);
  });

  testWidgets('inscription : quitter un dossier commencé demande confirmation', (tester) async {
    tester.view.physicalSize = const Size(800, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()..reponses['GET /prospecteurs/me/gains'] = (200, gains(estimation: 0));

    await tester.pumpWidget(applicationProspection(serveur, prospecteur, BrouillonsEnMemoire()));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('bouton-nouvelle-inscription')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('avancement-inscription')), findsOneWidget);

    await tester.enterText(find.byKey(const Key('champ-prenom')), 'Awa');
    await tester.pump();
    await tester.tap(find.byIcon(Icons.arrow_back_rounded));
    await tester.pumpAndSettle();
    expect(find.text('Abandonner ce dossier ?'), findsOneWidget);

    await tester.tap(find.text('Continuer la saisie'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('champ-prenom')), findsOneWidget);

    await tester.tap(find.byIcon(Icons.arrow_back_rounded));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('confirmer-abandon')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('champ-prenom')), findsNothing);
    expect(find.byKey(const Key('bouton-nouvelle-inscription')), findsOneWidget);
  });

  testWidgets('le gestionnaire voit les signaux et valide un dossier', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, <Object>[])
      ..reponses['GET /prospects'] = (200, [inscriptionJson('i1', 'SOUMISE', signaux: ['RAFALE'])])
      ..reponses['GET /prospects/i1'] = (200, inscriptionJson('i1', 'SOUMISE', signaux: ['RAFALE']))
      ..reponses['POST /prospects/i1/validation'] = (200, inscriptionJson('i1', 'CREATION_EN_COURS'));

    await tester.pumpWidget(applicationProspection(
        serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'}, nom: 'Koffi Yao')), BrouillonsEnMemoire(),
        backoffice: true));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('nav-prospection')));
    await tester.pumpAndSettle();

    expect(find.textContaining('RAFALE'), findsOneWidget);
    await tester.tap(find.text('Awa Koné'));
    await tester.pumpAndSettle();
    expect(find.text('Signaux anti-fraude'), findsOneWidget);
    expect(find.text('Commissions'), findsNothing, reason: "réservé à l'administrateur");

    await tester.tap(find.text('Valider et créer chez Yango'));
    await tester.pumpAndSettle();

    expect(serveur.requetes.any((r) => r.method == 'POST' && r.path == '/prospects/i1/validation'), isTrue);
    expect(find.text('Dossier validé'), findsOneWidget);
  });

  testWidgets('inscriptions : mêmes étapes pour chauffeurs et véhicules, créés chez Yango listés', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final demande = {
      'id': 'dv1', 'inscriptionId': 'i1', 'immatriculation': 'JK789LM01', 'marque': 'Suzuki', 'modele': 'Dzire',
      'annee': 2021, 'couleur': 'BLANC', 'boite': 'AUTOMATIQUE', 'statut': 'EN_ATTENTE', 'chauffeur': 'Awa Koné',
      'prospecteur': 'Inza Bamba', 'creeLe': '2026-11-20T10:00:00Z',
    };
    final serveur = FauxServeur()
      ..reponses['GET /avances'] = (200, <Object>[])
      ..reponses['GET /prospects'] = (200, [inscriptionJson('i1', 'CREEE')])
      ..reponses['GET /vehicules/demandes'] = (200, [demande])
      ..reponses['POST /vehicules/demandes/dv1/acceptation'] = (200, {'yangoCarId': 'car-1'});
    Finder etape(String libelle) =>
        find.descendant(of: find.byKey(const Key('etape-inscription')), matching: find.text(libelle));

    await tester.pumpWidget(applicationProspection(
        serveur, Session.depuisJeton(jeton({'GESTIONNAIRE'}, nom: 'Koffi Yao')), BrouillonsEnMemoire(),
        backoffice: true));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('nav-prospection')));
    await tester.pumpAndSettle();

    // Compteurs à valider sur chaque type.
    expect(find.text('Chauffeurs · 1'), findsOneWidget);
    expect(find.text('Véhicules · 1'), findsOneWidget);

    // « Créés chez Yango » couvre la création en cours et le profil créé.
    await tester.tap(etape('Créés chez Yango'));
    await tester.pumpAndSettle();
    final creees = serveur.requetes.lastWhere((r) => r.path == '/prospects');
    expect(creees.queryParameters['statut'], 'CREATION_EN_COURS,CREEE');
    expect(find.text('Chauffeur créé'), findsOneWidget);

    // Même étape côté véhicules : demandes acceptées.
    await tester.tap(find.text('Véhicules · 1'));
    await tester.pumpAndSettle();
    expect(serveur.requetes.lastWhere((r) => r.path == '/vehicules/demandes').queryParameters['statut'], 'ACCEPTEE');

    await tester.tap(etape('À valider'));
    await tester.pumpAndSettle();
    // Déjà chargée pour le compteur : la file s'affiche sans nouvel appel.
    expect(find.text('JK789LM01 · Suzuki Dzire'), findsOneWidget);
    await tester.tap(find.byKey(const Key('accepter-demande-dv1')));
    await tester.pumpAndSettle();
    expect(serveur.requetes.any((r) => r.method == 'POST' && r.path == '/vehicules/demandes/dv1/acceptation'), isTrue);
    expect(find.text('Véhicule JK789LM01 créé chez Yango et lié'), findsOneWidget);

    await tester.tap(etape('Tous'));
    await tester.pumpAndSettle();
    expect(serveur.requetes.lastWhere((r) => r.path == '/vehicules/demandes').queryParameters['statut'],
        'EN_ATTENTE,ACCEPTEE,REFUSEE');
  });
}
