import 'package:go_router/go_router.dart';

import '../features/auth/presentation/widgets/proposition_biometrie.dart';
import '../features/prospection/domain/entities/inscription.dart';
import '../features/prospection/presentation/pages/accueil_prospecteur_page.dart';
import '../features/prospection/presentation/pages/nouvelle_inscription_page.dart';
import '../features/prospection/presentation/pages/profil_chauffeur_page.dart';
import '../features/validation_connexion/presentation/pages/connexions_a_valider_page.dart';
import 'cible.dart';

/// Espace du prospecteur : inscriptions, gains et connexions de ses chauffeurs à valider.
final espaceProspecteur = Espace(
  racine: '/prospecteur',
  accueil: '/prospecteur',
  ouvertA: (session) => session.estProspecteur,
  routes: (page) => [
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
  ],
);
