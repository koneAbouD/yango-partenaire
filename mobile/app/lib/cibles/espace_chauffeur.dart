import 'package:go_router/go_router.dart';
import 'package:tmk_push/tmk_push.dart';

import '../features/auth/presentation/widgets/proposition_biometrie.dart';
import '../features/avance/presentation/pages/recharge_page.dart';
import '../features/avance/presentation/pages/suivi_avance_page.dart';
import '../features/changement_numero/presentation/pages/changement_numero_page.dart';
import '../features/fidelite/presentation/pages/fidelite_page.dart';
import '../features/notification/presentation/pages/notifications_page.dart';
import '../features/remboursement/presentation/pages/historique_page.dart';
import '../features/reparation_yango/presentation/pages/reparation_yango_page.dart';
import '../features/situation/presentation/pages/accueil_page.dart';
import '../features/situation/presentation/pages/rembourser_page.dart';
import '../features/vehicule/presentation/pages/changement_vehicule_page.dart';
import '../features/notification/presentation/providers/push_providers.dart';
import 'cible.dart';
import 'suivis_chauffeur.dart';

/// Espace du chauffeur, seul à recevoir les notifications push.
final espaceChauffeur = Espace(
  racine: '/chauffeur',
  accueil: '/chauffeur',
  ouvertA: (session) => session.estChauffeur,
  // Sans google-services.json, l'échec est absorbé et l'application démarre.
  preparer: () => PushService.instance.initialiser(),
  surcharges: [notificationsPushProvider.overrideWithValue(const NotificationsPushFirebase())],
  suivis: [cyclePushProvider, suiviNumeroProvider],
  routes: (page) => [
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
  ],
);
