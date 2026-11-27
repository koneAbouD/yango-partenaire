import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/providers/core_providers.dart';
import '../../core/widgets/app_header.dart';
import '../../features/auth/domain/entities/session.dart';
import '../../features/auth/presentation/providers/auth_controller.dart';

class _Entree {
  const _Entree(this.chemin, this.libelle, this.icone, {this.adminSeulement = false});

  final String chemin;
  final String libelle;
  final IconData icone;
  final bool adminSeulement;
}

const _entrees = [
  _Entree('/gestion/avances', 'Avances', Icons.bolt),
  _Entree('/gestion/recouvrement', 'Recouvrement', Icons.assignment_late_outlined),
  _Entree('/gestion/chauffeurs', 'Chauffeurs', Icons.people_outline),
  _Entree('/gestion/inscriptions', 'Inscriptions', Icons.how_to_reg_outlined),
  _Entree('/gestion/alertes', 'Alertes', Icons.notifications_outlined),
  _Entree('/gestion/connexions', 'Connexions', Icons.verified_user_outlined),
  _Entree('/gestion/recompenses', 'Récompenses', Icons.redeem_outlined),
  _Entree('/gestion/promotions', 'Promotions', Icons.campaign_outlined),
  _Entree('/gestion/niveaux', 'Niveaux', Icons.military_tech_outlined, adminSeulement: true),
  _Entree('/gestion/prospecteurs', 'Prospecteurs', Icons.badge_outlined, adminSeulement: true),
  _Entree('/gestion/commissions', 'Commissions', Icons.payments_outlined, adminSeulement: true),
  _Entree('/gestion/tableau-de-bord', 'Tableau de bord', Icons.insights, adminSeulement: true),
  _Entree('/gestion/yango', 'Intégration Yango', Icons.sync_alt, adminSeulement: true),
];

/// Navigation du back-office : rail latéral sur grand écran, tiroir sur téléphone.
class CoquilleGestion extends ConsumerWidget {
  const CoquilleGestion({super.key, required this.child, required this.chemin});

  final Widget child;
  final String chemin;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final Session? session = ref.watch(sessionProvider).valueOrNull;
    final entrees = _entrees.where((e) => !e.adminSeulement || (session?.estAdmin ?? false)).toList();
    final index = entrees.indexWhere((e) => chemin.startsWith(e.chemin));
    final large = MediaQuery.sizeOf(context).width >= 900;
    final titre = index < 0 ? 'Back-office' : entrees[index].libelle;
    // Mobile : déconnexion, code d'accès et biométrie sont dans Réglages ; le back-office web, sans code d'accès,
    // garde la déconnexion directe.
    final action = ref.watch(configProvider).codeAcces
        ? AppHeaderAction(
            key: const Key('entete-reglages'),
            icon: Icons.settings_outlined,
            tooltip: 'Réglages',
            onTap: () => context.push('/reglages'))
        : AppHeaderAction(
            key: const Key('entete-deconnexion'),
            icon: Icons.logout_rounded,
            tooltip: 'Se déconnecter',
            onTap: () => ref.read(authControllerProvider.notifier).deconnecter());

    if (!large) {
      return Scaffold(
        appBar: AppBar(title: Text(titre), actions: [Padding(padding: const EdgeInsets.only(right: 12), child: action)]),
        drawer: NavigationDrawer(
          selectedIndex: index < 0 ? null : index,
          onDestinationSelected: (i) {
            Navigator.pop(context);
            context.go(entrees[i].chemin);
          },
          children: [
            Padding(padding: const EdgeInsets.all(16), child: Text(session?.nom ?? '')),
            for (final e in entrees) NavigationDrawerDestination(icon: Icon(e.icone), label: Text(e.libelle)),
          ],
        ),
        body: child,
      );
    }
    return Scaffold(
      body: Row(children: [
        NavigationRail(
          extended: MediaQuery.sizeOf(context).width >= 1200,
          selectedIndex: index < 0 ? null : index,
          onDestinationSelected: (i) => context.go(entrees[i].chemin),
          leading: Padding(
            padding: const EdgeInsets.symmetric(vertical: 16),
            child: Text('Partenaire', style: Theme.of(context).textTheme.titleMedium),
          ),
          trailing: Expanded(child: Align(
              alignment: Alignment.bottomCenter,
              child: Padding(padding: const EdgeInsets.only(bottom: 16), child: action))),
          destinations: [
            for (final e in entrees) NavigationRailDestination(icon: Icon(e.icone), label: Text(e.libelle)),
          ],
        ),
        const VerticalDivider(width: 1),
        Expanded(
          child: Scaffold(appBar: AppBar(title: Text(titre)), body: child),
        ),
      ]),
    );
  }
}
