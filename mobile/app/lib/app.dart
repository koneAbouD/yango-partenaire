import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import 'core/providers/core_providers.dart';
import 'core/theme/app_theme.dart';
import 'features/auth/domain/repositories/auth_repository.dart';
import 'features/auth/presentation/pages/connexion_page.dart';
import 'features/avance/presentation/pages/avances_page.dart';
import 'features/avance/presentation/pages/recharge_page.dart';
import 'features/avance/presentation/pages/suivi_avance_page.dart';
import 'features/chauffeur/presentation/pages/chauffeurs_page.dart';
import 'features/chauffeur/presentation/pages/fiche_chauffeur_page.dart';
import 'features/fidelite/presentation/pages/fidelite_page.dart';
import 'features/fidelite/presentation/pages/niveaux_page.dart';
import 'features/fidelite/presentation/pages/promotions_page.dart';
import 'features/fidelite/presentation/pages/recompenses_page.dart';
import 'features/integration_yango/presentation/pages/integration_yango_page.dart';
import 'features/notification/presentation/pages/alertes_page.dart';
import 'features/notification/presentation/pages/notifications_page.dart';
import 'features/prospection/presentation/pages/accueil_prospecteur_page.dart';
import 'features/prospection/presentation/pages/commissions_page.dart';
import 'features/prospection/presentation/pages/inscription_detail_page.dart';
import 'features/prospection/presentation/pages/inscriptions_page.dart';
import 'features/prospection/presentation/pages/nouvelle_inscription_page.dart';
import 'features/prospection/presentation/pages/prospecteurs_page.dart';
import 'features/recouvrement/presentation/pages/recouvrement_page.dart';
import 'features/recouvrement/presentation/pages/tableau_de_bord_page.dart';
import 'features/remboursement/presentation/pages/historique_page.dart';
import 'features/situation/presentation/pages/accueil_page.dart';
import 'features/situation/presentation/pages/rembourser_page.dart';
import 'screens/gestion/coquille_gestion.dart';

/// Rafraîchit le routeur à chaque changement de session.
class _EcouteSession extends ChangeNotifier {
  _EcouteSession(AuthRepository auth) {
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
  final auth = ref.watch(authRepositoryProvider);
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
          : backoffice
              ? '/connexion'
              : session.estChauffeur
                  ? '/chauffeur'
                  : (session.estProspecteur ? '/prospecteur' : '/connexion');
      if (chemin == '/' || chemin == '/connexion') return accueil == '/connexion' && chemin == '/connexion' ? null : accueil;
      if (chemin.startsWith('/gestion') && !session.estGestion) return accueil;
      if (chemin.startsWith('/chauffeur') && (backoffice || !session.estChauffeur)) return accueil;
      if (chemin.startsWith('/prospecteur') && (backoffice || !session.estProspecteur)) return accueil;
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
        GoRoute(path: 'fidelite', builder: (_, _) => const FidelitePage()),
      ]),
      GoRoute(path: '/prospecteur', builder: (_, _) => const AccueilProspecteurPage(), routes: [
        GoRoute(path: 'inscription', builder: (_, _) => const NouvelleInscriptionPage()),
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
          GoRoute(path: '/gestion/inscriptions', builder: (_, _) => const InscriptionsPage(), routes: [
            GoRoute(
                path: ':id', builder: (_, etat) => InscriptionDetailPage(inscriptionId: etat.pathParameters['id']!)),
          ]),
          GoRoute(path: '/gestion/prospecteurs', builder: (_, _) => const ProspecteursPage()),
          GoRoute(path: '/gestion/commissions', builder: (_, _) => const CommissionsPage()),
          GoRoute(path: '/gestion/recompenses', builder: (_, _) => const RecompensesPage()),
          GoRoute(path: '/gestion/promotions', builder: (_, _) => const PromotionsPage()),
          GoRoute(path: '/gestion/niveaux', builder: (_, _) => const NiveauxPage()),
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
        theme: AppTheme.clair(),
      );
}
