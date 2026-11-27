import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import 'core/theme/app_theme.dart';
import 'features/auth/presentation/pages/choix_code_page.dart';
import 'features/auth/presentation/pages/connexion_page.dart';
import 'features/auth/presentation/pages/reprise_code_page.dart';
import 'features/auth/presentation/widgets/proposition_biometrie.dart';
import 'features/auth/presentation/pages/verrou_page.dart';
import 'features/auth/presentation/providers/auth_controller.dart';
import 'features/auth/presentation/providers/etat_auth.dart';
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
import 'features/reglages/presentation/pages/reglages_page.dart';
import 'features/vehicule/presentation/pages/changement_vehicule_page.dart';
import 'screens/gestion/coquille_gestion.dart';

/// Routes communes aux deux cibles. Le back-office web n'ouvre que l'espace gestion. L'état d'authentification
/// (ADR 0013) décide de l'écran : connexion, code d'accès à choisir ou à saisir, ou espace de l'utilisateur.
final routeurProvider = Provider.family<GoRouter, bool>((ref, backoffice) {
  final ecoute = ValueNotifier<EtatAuth>(ref.read(authControllerProvider));
  ref.listen(authControllerProvider, (_, etat) => ecoute.value = etat);
  ref.onDispose(ecoute.dispose);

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
        case NonConnecte():
          return chemin.startsWith('/connexion') ? null : '/connexion';
        case Connecte(:final session):
          final accueil = session.estGestion
              ? '/gestion/avances'
              : backoffice
                  ? '/connexion'
                  : session.estChauffeur
                      ? '/chauffeur'
                      : (session.estProspecteur ? '/prospecteur' : '/connexion');
          if (chemin == '/' || chemin.startsWith('/connexion') || chemin == '/verrou' || chemin.startsWith('/code')) {
            return accueil == chemin ? null : accueil;
          }
          if (chemin.startsWith('/gestion') && !session.estGestion) return accueil;
          if (chemin.startsWith('/chauffeur') && (backoffice || !session.estChauffeur)) return accueil;
          if (chemin.startsWith('/prospecteur') && (backoffice || !session.estProspecteur)) return accueil;
          if (chemin == '/reglages' && backoffice) return accueil;
          return null;
      }
    },
    routes: [
      GoRoute(path: '/', builder: (_, _) => const Scaffold(body: Center(child: CircularProgressIndicator()))),
      GoRoute(path: '/connexion', builder: (_, _) => ConnexionPage(backoffice: backoffice)),
      GoRoute(path: '/verrou', builder: (_, _) => const VerrouPage()),
      GoRoute(
          path: '/code/choix',
          builder: (_, _) => ChoixCodePage(
              nom: switch (ecoute.value) { ChoixCode(:final nom) => nom, _ => null })),
      GoRoute(path: '/code/reprise', builder: (_, _) => const RepriseCodePage()),
      GoRoute(path: '/reglages', builder: (_, _) => const ReglagesPage()),
      GoRoute(path: '/chauffeur', builder: (_, _) => const PropositionBiometrie(child: AccueilChauffeurPage()), routes: [
        GoRoute(path: 'recharge', builder: (_, _) => const RechargePage()),
        GoRoute(path: 'avances/:id', builder: (_, etat) => SuiviAvancePage(avanceId: etat.pathParameters['id']!)),
        GoRoute(path: 'historique', builder: (_, _) => const HistoriquePage()),
        GoRoute(path: 'rembourser', builder: (_, _) => const RembourserPage()),
        GoRoute(path: 'notifications', builder: (_, _) => const NotificationsPage()),
        GoRoute(path: 'fidelite', builder: (_, _) => const FidelitePage()),
        GoRoute(path: 'vehicule', builder: (_, _) => const ChangementVehiculePage()),
      ]),
      GoRoute(path: '/prospecteur', builder: (_, _) => const PropositionBiometrie(child: AccueilProspecteurPage()), routes: [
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
        // Chaque toucher réarme le compteur d'inactivité de la session (verrouillage au bout de 15 min).
        builder: (context, enfant) => Listener(
          behavior: HitTestBehavior.translucent,
          onPointerDown: (_) => ref.read(gestionnaireSessionProvider).activite(),
          child: enfant,
        ),
      );
}
