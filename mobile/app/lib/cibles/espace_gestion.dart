import 'package:go_router/go_router.dart';

import '../features/aujourdhui/presentation/pages/aujourdhui_page.dart';
import '../features/avance/presentation/pages/avances_page.dart';
import '../features/changement_numero/presentation/pages/numeros_a_verifier_page.dart';
import '../features/chauffeur/presentation/pages/chauffeurs_page.dart';
import '../features/chauffeur/presentation/pages/fiche_chauffeur_page.dart';
import '../features/chauffeur/presentation/pages/fiche_vehicule_page.dart';
import '../features/chauffeur/presentation/pages/vehicules_parc_page.dart';
import '../features/fidelite/presentation/pages/niveaux_page.dart';
import '../features/fidelite/presentation/pages/promotions_page.dart';
import '../features/fidelite/presentation/pages/recompenses_page.dart';
import '../features/integration_yango/presentation/pages/integration_yango_page.dart';
import '../features/notification/presentation/pages/alertes_page.dart';
import '../features/prospection/presentation/pages/commissions_page.dart';
import '../features/prospection/presentation/pages/inscription_detail_page.dart';
import '../features/prospection/presentation/pages/inscriptions_page.dart';
import '../features/prospection/presentation/pages/prospecteurs_page.dart';
import '../features/recouvrement/presentation/pages/recouvrement_page.dart';
import '../features/recouvrement/presentation/pages/tableau_de_bord_page.dart';
import '../features/validation_connexion/presentation/widgets/liste_connexions_a_valider.dart';
import '../screens/gestion/coquille_gestion.dart';
import 'cible.dart';

/// Espace de la gestion : back-office web et application complète.
final espaceGestion = Espace(
  racine: '/gestion',
  accueil: '/gestion/aujourdhui',
  ouvertA: (session) => session.estGestion,
  // La coquille gère elle-même la barre du système.
  routes: (_) => [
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
