import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../core/widgets/zone_barre_systeme.dart';
import '../features/auth/domain/entities/resultat_connexion.dart';
import '../features/auth/presentation/pages/attente_validation_page.dart';
import '../features/auth/presentation/pages/choix_code_page.dart';
import '../features/auth/presentation/pages/connexion_page.dart';
import '../features/auth/presentation/pages/demande_code_page.dart';
import '../features/auth/presentation/pages/reprise_code_page.dart';
import '../features/auth/presentation/pages/verrou_page.dart';
import '../features/auth/presentation/providers/auth_controller.dart';
import '../features/auth/presentation/providers/etat_auth.dart';
import '../features/reglages/presentation/pages/reglages_page.dart';
import 'cible.dart';

/// Routes communes à toutes les cibles, plus celles des espaces de la [Cible]. L'état d'authentification (ADR 0013)
/// décide de l'écran : connexion, code d'accès à choisir ou à saisir, ou espace de l'utilisateur.
final routeurProvider = Provider<GoRouter>((ref) {
  final cible = ref.watch(cibleProvider);
  final backoffice = cible.backoffice;
  final ecoute = ValueNotifier<EtatAuth>(ref.read(authControllerProvider));
  ref.listen(authControllerProvider, (_, etat) => ecoute.value = etat);
  ref.onDispose(ecoute.dispose);

  // Mobile : chaque page s'arrête au-dessus de la barre de navigation du système (bord à bord). La coquille de
  // gestion s'en charge elle-même ; le web n'a pas de barre système.
  Widget page(Widget ecran) => backoffice ? ecran : ZoneBarreSysteme(child: ecran);

  return GoRouter(
    initialLocation: '/',
    refreshListenable: ecoute,
    redirect: (context, etatRoute) {
      final chemin = etatRoute.matchedLocation;
      switch (ecoute.value) {
        case EtatInconnu():
          return chemin == '/' ? null : '/';
        case Verrouille():
          return chemin == '/verrou' ? null : '/verrou';
        case ChoixCode():
          return chemin == '/code/choix' ? null : '/code/choix';
        case RepriseCode():
          return chemin == '/code/reprise' ? null : '/code/reprise';
        case NouveauCodeDemande():
          return chemin == '/code/demande' ? null : '/code/demande';
        case NonConnecte():
          return chemin.startsWith('/connexion') ? null : '/connexion';
        case Connecte(:final session):
          // Sans espace dans cette application, la page de connexion l'annonce et propose de changer de compte.
          final accueil = cible.espaceDe(session)?.accueil ?? '/connexion';
          if (chemin == '/' || chemin.startsWith('/connexion') || chemin == '/verrou' || chemin.startsWith('/code')) {
            return accueil == chemin ? null : accueil;
          }
          if (cible.espaces.any((e) => e.contient(chemin) && !e.ouvertA(session))) return accueil;
          if (chemin == '/reglages' && backoffice) return accueil;
          return null;
      }
    },
    routes: [
      GoRoute(path: '/', builder: (_, _) => page(const Scaffold(body: Center(child: CircularProgressIndicator())))),
      GoRoute(path: '/connexion', builder: (_, _) => page(ConnexionPage(backoffice: backoffice)), routes: [
        GoRoute(path: 'validation', builder: (_, etat) => page(AttenteValidationPage(demande: etat.extra! as DemandeValidation))),
      ]),
      GoRoute(path: '/verrou', builder: (_, _) => page(const VerrouPage())),
      GoRoute(
          path: '/code/choix',
          builder: (_, _) => page(ChoixCodePage(
              nom: switch (ecoute.value) { ChoixCode(:final nom) => nom, _ => null }))),
      GoRoute(path: '/code/reprise', builder: (_, _) => page(const RepriseCodePage())),
      GoRoute(path: '/code/demande', builder: (_, _) => page(const DemandeCodePage())),
      GoRoute(path: '/reglages', builder: (_, _) => page(const ReglagesPage())),
      for (final espace in cible.espaces) ...espace.routes(page),
    ],
  );
});
