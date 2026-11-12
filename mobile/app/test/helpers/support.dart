import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:partenaire/app.dart';
import 'package:partenaire/core/config/app_config.dart';
import 'package:partenaire/core/network/api_client.dart';
import 'package:partenaire/core/providers/core_providers.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';
import 'package:partenaire/features/auth/domain/repositories/auth_repository.dart';

/// Jeton JWT non signé portant des rôles et un téléphone (le backend n'est pas appelé en test).
String jeton(Set<String> roles, {String nom = 'Awa Koné', String? telephone}) {
  String partie(Map<String, Object?> m) => base64Url.encode(utf8.encode(jsonEncode(m))).replaceAll('=', '');
  return '${partie({'alg': 'none'})}.${partie({
    'name': nom,
    'telephone': telephone,
    'realm_access': {'roles': roles.toList()},
  })}.signature';
}

class FausseAuthentification implements AuthRepository {
  FausseAuthentification([this._session, this.erreurInitialisation]);

  @override
  final String? erreurInitialisation;

  Session? _session;
  final _flux = StreamController<Session?>.broadcast();

  @override
  Session? get courante => _session;

  @override
  Stream<Session?> get sessions => _flux.stream;

  @override
  Future<void> initialiser() async {}

  @override
  Future<void> connecter() async {}

  @override
  Future<void> deconnecter() async {
    _session = null;
    _flux.add(null);
  }
}

/// Serveur API simulé : « MÉTHODE chemin » → (statut, corps JSON).
class FauxServeur implements HttpClientAdapter {
  final Map<String, (int, Object?)> reponses = {};
  final List<RequestOptions> requetes = [];

  @override
  Future<ResponseBody> fetch(RequestOptions options, Stream<Uint8List>? requestStream, Future<void>? cancelFuture) async {
    requetes.add(options);
    final (statut, corps) = reponses['${options.method} ${options.path}'] ?? (404, null);
    return ResponseBody.fromString(corps == null ? '' : jsonEncode(corps), statut,
        headers: {Headers.contentTypeHeader: ['application/json']});
  }

  @override
  void close({bool force = false}) {}
}

Dio dioSimule(FauxServeur serveur) => Dio(BaseOptions(baseUrl: 'http://api.test/api/v1'))..httpClientAdapter = serveur;

ApiClient clientSimule(FauxServeur serveur) => ApiClient(dioSimule(serveur));

Widget application(FauxServeur serveur, Session? session, {bool backoffice = false}) => ProviderScope(
      overrides: [
        configProvider.overrideWithValue(Config.mobile()),
        authRepositoryProvider.overrideWithValue(FausseAuthentification(session)),
        dioProvider.overrideWithValue(dioSimule(serveur)),
      ],
      child: ApplicationPartenaire(backoffice: backoffice),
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
