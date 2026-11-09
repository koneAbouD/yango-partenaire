import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import 'auth/authentification.dart';
import 'chauffeur/accueil_page.dart';
import 'chauffeur/historique_page.dart';
import 'chauffeur/recharge_page.dart';
import 'connexion_page.dart';
import 'gestion/avances_page.dart';
import 'gestion/chauffeurs_page.dart';
import 'gestion/coquille.dart';
import 'gestion/pilotage_pages.dart';
import 'gestion/recouvrement_page.dart';
import 'providers.dart';

/// Rafraîchit le routeur à chaque changement de session.
class _EcouteSession extends ChangeNotifier {
  _EcouteSession(Authentification auth) {
    _abonnement = auth.sessions.listen((_) => notifyListeners());
  }

  late final StreamSubscription<Object?> _abonnement;

  @override
  void dispose() {
    _abonnement.cancel();
    super.dispose();
  }
}

/// Routes communes aux deux cibles. Le back-office web n'ouvre que l'espace gestion.
final routeurProvider = Provider.family<GoRouter, bool>((ref, backoffice) {
  final auth = ref.watch(authProvider);
  final ecoute = _EcouteSession(auth);
  ref.onDispose(ecoute.dispose);

  return GoRouter(
    initialLocation: '/',
    refreshListenable: ecoute,
    redirect: (context, etat) {
      final session = auth.courante;
      final chemin = etat.matchedLocation;
      if (session == null) return chemin == '/connexion' ? null : '/connexion';
      final accueil = session.estGestion
          ? '/gestion/avances'
          : (!backoffice && session.estChauffeur ? '/chauffeur' : '/connexion');
      if (chemin == '/' || chemin == '/connexion') return accueil == '/connexion' && chemin == '/connexion' ? null : accueil;
      if (chemin.startsWith('/gestion') && !session.estGestion) return accueil;
      if (chemin.startsWith('/chauffeur') && (backoffice || !session.estChauffeur)) return accueil;
      return null;
    },
    routes: [
      GoRoute(path: '/', builder: (_, _) => const SizedBox.shrink()),
      GoRoute(path: '/connexion', builder: (_, _) => ConnexionPage(backoffice: backoffice)),
      GoRoute(path: '/chauffeur', builder: (_, _) => const AccueilChauffeurPage(), routes: [
        GoRoute(path: 'recharge', builder: (_, _) => const RechargePage()),
        GoRoute(path: 'avances/:id', builder: (_, etat) => SuiviAvancePage(avanceId: etat.pathParameters['id']!)),
        GoRoute(path: 'historique', builder: (_, _) => const HistoriquePage()),
        GoRoute(path: 'rembourser', builder: (_, _) => const RembourserPage()),
        GoRoute(path: 'notifications', builder: (_, _) => const NotificationsPage()),
      ]),
      ShellRoute(
        builder: (_, etat, child) => CoquilleGestion(chemin: etat.matchedLocation, child: child),
        routes: [
          GoRoute(path: '/gestion/avances', builder: (_, _) => const AvancesPage()),
          GoRoute(path: '/gestion/recouvrement', builder: (_, _) => const RecouvrementPage()),
          GoRoute(path: '/gestion/chauffeurs', builder: (_, _) => const ChauffeursPage(), routes: [
            GoRoute(path: ':id', builder: (_, etat) => FicheChauffeurPage(chauffeurId: etat.pathParameters['id']!)),
          ]),
          GoRoute(path: '/gestion/alertes', builder: (_, _) => const AlertesPage()),
          GoRoute(path: '/gestion/tableau-de-bord', builder: (_, _) => const TableauDeBordPage()),
          GoRoute(path: '/gestion/yango', builder: (_, _) => const IntegrationYangoPage()),
        ],
      ),
    ],
  );
});

class ApplicationPartenaire extends ConsumerWidget {
  const ApplicationPartenaire({super.key, this.backoffice = false});

  final bool backoffice;

  @override
  Widget build(BuildContext context, WidgetRef ref) => MaterialApp.router(
        title: backoffice ? 'Back-office Partenaire' : 'Partenaire Yango',
        debugShowCheckedModeBanner: false,
        routerConfig: ref.watch(routeurProvider(backoffice)),
        locale: const Locale('fr'),
        supportedLocales: const [Locale('fr')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        theme: ThemeData(
          colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFFFFCC00)),
          inputDecorationTheme: const InputDecorationTheme(border: OutlineInputBorder()),
        ),
      );
}
