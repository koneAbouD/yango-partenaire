import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import 'core/providers/core_providers.dart';
import 'core/theme/app_theme.dart';
import 'core/widgets/zone_barre_systeme.dart';
import 'features/auth/presentation/pages/choix_code_page.dart';
import 'features/auth/presentation/pages/connexion_page.dart';
import 'features/auth/presentation/pages/reprise_code_page.dart';
import 'features/auth/domain/entities/resultat_connexion.dart';
import 'features/auth/presentation/pages/attente_validation_page.dart';
import 'features/auth/presentation/widgets/proposition_biometrie.dart';
import 'features/auth/presentation/pages/verrou_page.dart';
import 'features/auth/presentation/providers/auth_controller.dart';
import 'features/auth/presentation/providers/etat_auth.dart';
import 'features/avance/presentation/pages/avances_page.dart';
import 'features/avance/presentation/pages/recharge_page.dart';
import 'features/avance/presentation/pages/suivi_avance_page.dart';
import 'features/changement_numero/presentation/pages/changement_numero_page.dart';
import 'features/changement_numero/domain/entities/demande_numero.dart';
import 'features/changement_numero/presentation/pages/numeros_a_verifier_page.dart';
import 'features/changement_numero/presentation/providers/changement_numero_providers.dart';
import 'features/changement_numero/presentation/widgets/feuille_refus.dart';
import 'features/chauffeur/presentation/pages/chauffeurs_page.dart';
import 'features/chauffeur/presentation/pages/fiche_chauffeur_page.dart';
import 'features/chauffeur/presentation/pages/fiche_vehicule_page.dart';
import 'features/chauffeur/presentation/pages/vehicules_parc_page.dart';
import 'features/fidelite/presentation/pages/fidelite_page.dart';
import 'features/fidelite/presentation/pages/niveaux_page.dart';
import 'features/fidelite/presentation/pages/promotions_page.dart';
import 'features/fidelite/presentation/pages/recompenses_page.dart';
import 'features/integration_yango/presentation/pages/integration_yango_page.dart';
import 'features/notification/presentation/pages/alertes_page.dart';
import 'features/notification/presentation/pages/notifications_page.dart';
import 'features/notification/presentation/providers/notification_providers.dart';
import 'features/notification/presentation/providers/push_providers.dart';
import 'features/prospection/domain/entities/inscription.dart';
import 'features/prospection/presentation/pages/accueil_prospecteur_page.dart';
import 'features/prospection/presentation/pages/commissions_page.dart';
import 'features/prospection/presentation/pages/inscription_detail_page.dart';
import 'features/prospection/presentation/pages/inscriptions_page.dart';
import 'features/prospection/presentation/pages/nouvelle_inscription_page.dart';
import 'features/prospection/presentation/pages/profil_chauffeur_page.dart';
import 'features/prospection/presentation/pages/prospecteurs_page.dart';
import 'features/recouvrement/presentation/pages/recouvrement_page.dart';
import 'features/recouvrement/presentation/pages/tableau_de_bord_page.dart';
import 'features/remboursement/presentation/pages/historique_page.dart';
import 'features/situation/presentation/pages/accueil_page.dart';
import 'features/situation/presentation/pages/rembourser_page.dart';
import 'features/reglages/presentation/pages/reglages_page.dart';
import 'features/validation_connexion/presentation/pages/connexions_a_valider_page.dart';
import 'features/validation_connexion/presentation/widgets/liste_connexions_a_valider.dart';
import 'features/vehicule/presentation/pages/changement_vehicule_page.dart';
import 'features/aujourdhui/presentation/pages/aujourdhui_page.dart';
import 'features/reparation_yango/presentation/pages/reparation_yango_page.dart';
import 'screens/gestion/coquille_gestion.dart';

/// Routes communes aux deux cibles. Le back-office web n'ouvre que l'espace gestion. L'état d'authentification
/// (ADR 0013) décide de l'écran : connexion, code d'accès à choisir ou à saisir, ou espace de l'utilisateur.
final routeurProvider = Provider.family<GoRouter, bool>((ref, backoffice) {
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
        case NonConnecte():
          return chemin.startsWith('/connexion') ? null : '/connexion';
        case Connecte(:final session):
          final accueil = session.estGestion
              ? '/gestion/aujourdhui'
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
      GoRoute(path: '/reglages', builder: (_, _) => page(const ReglagesPage())),
      GoRoute(path: '/chauffeur', builder: (_, _) => page(const PropositionBiometrie(child: AccueilChauffeurPage())), routes: [
        GoRoute(path: 'recharge', builder: (_, _) => page(const RechargePage())),
        GoRoute(path: 'avances/:id', builder: (_, etat) => page(SuiviAvancePage(avanceId: etat.pathParameters['id']!))),
        GoRoute(path: 'historique', builder: (_, _) => page(const HistoriquePage())),
        GoRoute(path: 'rembourser', builder: (_, _) => page(const RembourserPage())),
        GoRoute(path: 'notifications', builder: (_, _) => page(const NotificationsPage())),
        GoRoute(path: 'fidelite', builder: (_, _) => page(const FidelitePage())),
        GoRoute(path: 'reparer-yango', builder: (_, _) => page(const ReparationYangoPage())),
        GoRoute(path: 'numero', builder: (_, _) => page(const ChangementNumeroPage())),
        GoRoute(path: 'vehicule', builder: (_, _) => page(const ChangementVehiculePage())),
      ]),
      GoRoute(path: '/prospecteur', builder: (_, _) => page(const PropositionBiometrie(child: AccueilProspecteurPage())), routes: [
        GoRoute(path: 'inscription', builder: (_, _) => page(const NouvelleInscriptionPage())),
        GoRoute(path: 'connexions', builder: (_, _) => page(const ConnexionsAValiderPage())),
        GoRoute(
          path: 'chauffeurs/:id',
          pageBuilder: (_, etat) => transitionProfil(
            etat,
            page(ProfilChauffeurPage(
              inscriptionId: etat.pathParameters['id']!,
              apercu: etat.extra is Inscription ? etat.extra! as Inscription : null,
            )),
          ),
        ),
      ]),
      ShellRoute(
        builder: (_, etat, child) => CoquilleGestion(chemin: etat.matchedLocation, child: child),
        routes: [
          GoRoute(path: '/gestion/aujourdhui', builder: (_, _) => const AujourdhuiPage()),
          GoRoute(path: '/gestion/avances', builder: (_, _) => const AvancesPage()),
          GoRoute(path: '/gestion/recouvrement', builder: (_, _) => const RecouvrementPage()),
          GoRoute(path: '/gestion/chauffeurs', builder: (_, _) => const ChauffeursPage(), routes: [
            GoRoute(path: ':id', builder: (_, etat) => FicheChauffeurPage(chauffeurId: etat.pathParameters['id']!)),
          ]),
          GoRoute(path: '/gestion/alertes', builder: (_, _) => const AlertesPage()),
          GoRoute(path: '/gestion/vehicules', builder: (_, _) => const VehiculesParcPage(), routes: [
            GoRoute(path: ':id', builder: (_, etat) => FicheVehiculePage(yangoCarId: etat.pathParameters['id']!)),
          ]),
          GoRoute(path: '/gestion/numeros', builder: (_, _) => const NumerosAVerifierPage()),
          GoRoute(path: '/gestion/connexions', builder: (_, _) => const ListeConnexionsAValider(gestion: true)),
          GoRoute(
              path: '/gestion/inscriptions',
              builder: (_, etat) => InscriptionsPage(
                  type: etat.uri.queryParameters['type'] == 'vehicules'
                      ? TypeInscription.vehicules
                      : TypeInscription.chauffeurs),
              routes: [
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

/// Suit la session du téléphone : jeton déposé à l'ouverture d'une session chauffeur, liens différés tant que
/// l'application est sous clé, notification touchée ⇒ page des notifications. La déconnexion retire le jeton
/// (`AuthController.quitter` et `deconnecter`). Lu par l'application mobile seulement.
final cyclePushProvider = Provider<void>((ref) {
  final push = ref.watch(notificationsPushProvider);
  String? compteAttache;
  ref.listen<EtatAuth>(authControllerProvider, (_, etat) {
    switch (etat) {
      case Connecte(:final session):
        final compte = session.telephone ?? session.nom;
        if (session.estChauffeur && compteAttache != compte) {
          compteAttache = compte;
          unawaited(push.attacher(ref.read(pushRegistrarProvider)));
        }
        push.marquerPrete();
      case Verrouille(volontaire: true):
        // Déconnecté depuis les réglages : le jeton a été retiré, à redéposer à la réouverture.
        compteAttache = null;
        push.marquerVerrouillee();
      case Verrouille() || ChoixCode() || RepriseCode():
        push.marquerVerrouillee();
      case NonConnecte():
        compteAttache = null;
        push.marquerVerrouillee();
      case EtatInconnu():
        break;
    }
  });
  final abonnement = push.liens.listen((_) => ref.read(routeurProvider(false)).go('/chauffeur/notifications'));
  ref.onDispose(abonnement.cancel);
});

/// Suit la demande de changement de numéro du chauffeur connecté (ADR 0037), sur toutes les pages. Relue à la réception
/// d'une notification, au retour dans l'application, et toutes les [_relectureNumero] tant qu'elle est ouverte (les
/// notifications peuvent être coupées). Un refus est annoncé une fois. Lu par l'application mobile seulement.
final suiviNumeroProvider = Provider<void>((ref) {
  final chauffeur =
      ref.watch(authControllerProvider.select((etat) => etat is Connecte && etat.session.estChauffeur));
  if (!chauffeur) return;

  Timer? relecture;
  var ferme = false;
  var annonce = false;

  Future<void> annoncer(DemandeNumero demande) async {
    final compte = ref.read(compteNotificationsProvider);
    if (compte == null || annonce) return;
    annonce = true;
    try {
      final vus = ref.read(refusVusProvider);
      if (await vus.dejaVu(compte, demande) || ferme) return;
      // Après l'ouverture de l'espace chauffeur : la feuille se pose sur la page affichée.
      await WidgetsBinding.instance.endOfFrame;
      if (ferme) return;
      final routeur = ref.read(routeurProvider(false));
      final context = routeur.routerDelegate.navigatorKey.currentContext;
      if (context == null || !context.mounted) return;
      final telephone = ref.read(sessionProvider).valueOrNull?.telephone;
      final reponse = ouvrirFeuilleRefus(context, demande, telephone: telephone);
      await vus.retenir(compte, demande);
      if (await reponse != true || ferme) return;
      if (routeur.routerDelegate.currentConfiguration.last.matchedLocation != '/chauffeur/numero') {
        unawaited(routeur.push('/chauffeur/numero'));
      }
    } finally {
      annonce = false;
    }
  }

  void relire() => ref.invalidate(maDemandeNumeroProvider);

  ref.listen(maDemandeNumeroProvider, (_, valeur) {
    if (valeur.isLoading || !valeur.hasValue) return;
    final demande = valeur.value;
    if (demande == null || !demande.ouverte) {
      relecture?.cancel();
      relecture = null;
    } else {
      relecture ??= Timer.periodic(_relectureNumero, (_) {
        final etat = WidgetsBinding.instance.lifecycleState;
        if (etat == null || etat == AppLifecycleState.resumed) relire();
      });
    }
    if (demande != null && demande.refusRecent(DateTime.now())) unawaited(annoncer(demande));
  }, fireImmediately: true);

  final recues = ref.watch(notificationsPushProvider).recues.listen((_) {
    relire();
    ref.invalidate(mesNotificationsProvider);
  });
  final retour = AppLifecycleListener(onResume: relire);
  ref.onDispose(() {
    ferme = true;
    relecture?.cancel();
    recues.cancel();
    retour.dispose();
  });
});

const _relectureNumero = Duration(seconds: 20);

class ApplicationPartenaire extends ConsumerWidget {
  const ApplicationPartenaire({super.key, this.backoffice = false});

  final bool backoffice;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (!backoffice) {
      ref.watch(cyclePushProvider);
      ref.watch(suiviNumeroProvider);
    }
    return MaterialApp.router(
        title: backoffice ? 'Back-office Partenaire' : 'Partenaire TMK',
        debugShowCheckedModeBanner: false,
        routerConfig: ref.watch(routeurProvider(backoffice)),
        locale: const Locale('fr'),
        supportedLocales: const [Locale('fr')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        // Back-office web : thème de gestion, clair ou sombre selon le système.
        theme: backoffice ? AppTheme.gestion(Brightness.light) : AppTheme.clair(),
        darkTheme: backoffice ? AppTheme.gestion(Brightness.dark) : null,
        // Chaque toucher réarme le compteur d'inactivité de la session (verrouillage au bout de 15 min).
        builder: (context, enfant) => Listener(
          behavior: HitTestBehavior.translucent,
          onPointerDown: (_) => ref.read(gestionnaireSessionProvider).activite(),
          child: enfant,
        ),
      );
  }
}
