import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/cibles/cible.dart';
import 'package:partenaire/cibles/cible_backoffice.dart';
import 'package:partenaire/cibles/cible_complete.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/network/api_client.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/auth/presentation/providers/auth_controller.dart';
import 'package:partenaire/features/auth/presentation/providers/etat_auth.dart';
import 'package:tmk_pin/tmk_pin.dart';

/// Jeton JWT non signé portant des rôles et un téléphone (le backend n'est pas appelé en test).
String jeton(Set<String> roles, {String nom = 'Awa Koné', String? telephone, String? identifiant}) {
  String partie(Map<String, Object?> m) => base64Url.encode(utf8.encode(jsonEncode(m))).replaceAll('=', '');
  return '${partie({'alg': 'none'})}.${partie({
    'name': nom,
    'given_name': nom.split(' ').first,
    'family_name': nom.split(' ').skip(1).join(' '),
    'telephone': telephone,
    'preferred_username': ?identifiant,
    'resource_access': {
      'partenaire-backend': {'roles': roles.toList()},
    },
    // Rôles du realm partagé avec VTC Manager : sans effet dans Partenaire.
    'realm_access': {'roles': ['ADMIN']},
  })}.signature';
}

/// Contrôleur d'authentification à état fixe : l'écran testé s'ouvre directement connecté (ou non).
class AuthControleurFixe extends AuthController {
  AuthControleurFixe(this._initial);

  final EtatAuth _initial;

  @override
  EtatAuth build() => _initial;

  @override
  Future<void> deconnecter() async => state = const NonConnecte();

  @override
  Future<void> quitter() async => state = const Verrouille(volontaire: true);

  /// Fait passer la session par un état donné (verrou, reconnexion…).
  void forcer(EtatAuth etat) => state = etat;

  /// Pas de code ni de biométrie dans ces tests : rien à proposer à l'accueil.
  @override
  Future<BiometricAvailability?> biometrieAProposer() async => null;

  @override
  Future<BiometricAvailability> disponibiliteBiometrie() async => BiometricAvailability.indisponible;

  @override
  Future<bool> biometrieActive() async => false;

  @override
  Future<bool> rafraichir() async => false;

  @override
  Future<SessionAppareil?> sessionAppareil() async =>
      const SessionAppareil(jeton: 'jeton-appareil', appareilId: 'tel-1');
}

Override authFixe(Session? session) =>
    authControllerProvider.overrideWith(() => AuthControleurFixe(session == null ? const NonConnecte() : Connecte(session)));

/// Serveur API simulé : « MÉTHODE chemin » → (statut, corps JSON).
class FauxServeur implements HttpClientAdapter {
  final Map<String, (int, Object?)> reponses = {};
  final List<RequestOptions> requetes = [];

  /// Latence simulée par route (« GET /chemin »), pour observer les états de chargement.
  final Map<String, Duration> delais = {};

  @override
  Future<ResponseBody> fetch(RequestOptions options, Stream<Uint8List>? requestStream, Future<void>? cancelFuture) async {
    requetes.add(options);
    final delai = delais['${options.method} ${options.path}'];
    if (delai != null) await Future<void>.delayed(delai);
    final (statut, corps) = reponses['${options.method} ${options.path}'] ?? (404, null);
    return ResponseBody.fromString(corps == null ? '' : jsonEncode(corps), statut,
        headers: {Headers.contentTypeHeader: ['application/json']});
  }

  @override
  void close({bool force = false}) {}
}

Dio dioSimule(FauxServeur serveur) => Dio(BaseOptions(baseUrl: 'http://api.test/api/v1'))..httpClientAdapter = serveur;

ApiClient clientSimule(FauxServeur serveur) => ApiClient(dioSimule(serveur));

Widget application(FauxServeur serveur, Session? session,
        {bool backoffice = false, Cible? cible, List<Override> surcharges = const []}) =>
    ProviderScope(
      overrides: [
        configProvider.overrideWithValue(Config.mobile()),
        cibleProvider.overrideWithValue(cible ?? (backoffice ? cibleBackoffice : cibleComplete)),
        authFixe(session),
        dioProvider.overrideWithValue(dioSimule(serveur)),
        dioPublicProvider.overrideWithValue(dioSimule(serveur)),
        ...surcharges,
      ],
      child: const ApplicationPartenaire(),
    );

Map<String, Object?> situation({int disponible = 6000, int encours = 4000, List<String> blocages = const []}) => {
      'chauffeurId': 'c1', 'nom': 'Awa Koné', 'niveau': 'BRONZE', 'plafond': 10000, 'encours': encours,
      'enAttente': 0, 'creditDisponible': disponible,
      'prochaineEcheance': DateTime.now().add(const Duration(days: 1)).toUtc().toIso8601String(),
      'montantProchaineEcheance': encours, 'retenueAutomatiqueActive': true, 'soldeYango': 1500, 'points': 0,
      'motifsBlocage': blocages,
    };

Map<String, Object?> avance(String id, String statut, {int montant = 5000, List<Object> echeances = const []}) => {
      'id': id, 'chauffeurId': 'c1', 'montant': montant, 'statut': statut, 'niveau': 'BRONZE',
      'demandeePar': 'awa', 'demandeeLe': '2026-11-09T10:00:00Z', 'echeances': echeances,
    };

/// Choisit une option d'une [ListeDeroulantePremium] : recherche par la frappe, puis toucher l'entrée du menu.
Future<void> choisirDansListe(WidgetTester tester, Key cle, String valeur) async {
  final champ = find.descendant(of: find.byKey(cle), matching: find.byType(TextField));
  await tester.ensureVisible(champ);
  await tester.tap(champ);
  await tester.pumpAndSettle();
  await tester.enterText(champ, valeur);
  await tester.pumpAndSettle();
  await tester.tap(find.widgetWithText(MenuItemButton, valeur).last);
  await tester.pumpAndSettle();
}

/// Choisit la marque puis le modèle dans les listes déroulantes de la saisie d'un véhicule.
Future<void> choisirMarqueModele(WidgetTester tester, String marque, String modele) async {
  await choisirDansListe(tester, const Key('vehicule-marque'), marque);
  await choisirDansListe(tester, const Key('vehicule-modele'), modele);
}
