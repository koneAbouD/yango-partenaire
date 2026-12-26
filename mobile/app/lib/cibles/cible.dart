import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../features/auth/domain/entities/session.dart';

/// Espace d'un type d'utilisateur : ses routes et ce qu'il lui faut au démarrage. Une application n'embarque que le
/// code des espaces de sa [Cible] (ADR 0039) : ne jamais citer un espace depuis `app.dart` ou `demarrage.dart`.
class Espace {
  const Espace({
    required this.racine,
    required this.accueil,
    required this.ouvertA,
    required this.routes,
    this.preparer,
    this.surcharges = const [],
    this.suivis = const [],
  });

  /// Préfixe commun des routes de l'espace (« /chauffeur »).
  final String racine;

  /// Première page après la connexion.
  final String accueil;
  final bool Function(Session session) ouvertA;

  /// Routes de l'espace ; `page` pose l'enveloppe propre à la plateforme.
  final List<RouteBase> Function(Widget Function(Widget ecran) page) routes;

  /// Appelé avant l'affichage de l'application.
  final Future<void> Function()? preparer;
  final List<Override> surcharges;

  /// Providers gardés actifs tant que l'application est ouverte.
  final List<ProviderListenable<void>> suivis;

  bool contient(String chemin) => chemin == racine || chemin.startsWith('$racine/');
}

/// Application construite à partir de cette base de code : un point d'entrée `main*.dart` par cible.
class Cible {
  const Cible({
    required this.titre,
    required this.espaces,
    this.backoffice = false,
    this.messageSansAcces = 'Ce compte n\'a pas accès à cet espace.',
  });

  final String titre;

  /// Du plus prioritaire au moins prioritaire, pour un compte qui a plusieurs rôles.
  final List<Espace> espaces;
  final bool backoffice;
  final String messageSansAcces;

  /// Espace où entre l'utilisateur, `null` s'il n'en a aucun dans cette application.
  Espace? espaceDe(Session session) => espaces.where((e) => e.ouvertA(session)).firstOrNull;
}

/// Surchargé au démarrage (`demarrer`) et dans les tests.
final cibleProvider = Provider<Cible>((_) => throw UnimplementedError('cibleProvider'));
