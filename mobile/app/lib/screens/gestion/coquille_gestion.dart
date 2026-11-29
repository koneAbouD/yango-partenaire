import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/providers/core_providers.dart';
import '../../features/auth/domain/entities/session.dart';
import '../../features/auth/presentation/providers/auth_controller.dart';

class _Entree {
  const _Entree(this.chemin, this.libelle, this.icone, this.description, {this.adminSeulement = false});

  final String chemin;
  final String libelle;
  final IconData icone;

  /// Sous-titre de l'en-tête de la page.
  final String description;
  final bool adminSeulement;
}

class _Section {
  const _Section(this.titre, this.entrees);

  final String titre;
  final List<_Entree> entrees;
}

const _sections = [
  _Section('Opérations', [
    _Entree('/gestion/avances', 'Avances', Icons.bolt_rounded, 'Demandes à valider, recharges en cours et en échec'),
    _Entree('/gestion/recouvrement', 'Recouvrement', Icons.assignment_late_outlined,
        'Dettes en retard : relancer, encaisser, passer en contentieux'),
    _Entree('/gestion/chauffeurs', 'Chauffeurs', Icons.people_alt_outlined, 'Fiches, situation de crédit et historique'),
    _Entree('/gestion/vehicules', 'Véhicules', Icons.directions_car_outlined,
        'Parc Yango : recherche par plaque, chauffeurs liés, ajout'),
    _Entree('/gestion/connexions', 'Connexions', Icons.verified_user_outlined,
        'Connexions sur un nouveau téléphone à confirmer'),
    _Entree('/gestion/alertes', 'Alertes', Icons.notifications_none_rounded, 'Ce qui demande votre attention'),
  ]),
  _Section('Prospection', [
    _Entree('/gestion/inscriptions', 'Inscriptions', Icons.how_to_reg_outlined,
        'Chauffeurs et véhicules des prospecteurs : validation, création chez Yango'),
    _Entree('/gestion/prospecteurs', 'Prospecteurs', Icons.badge_outlined, 'Équipe terrain et comptes de connexion',
        adminSeulement: true),
    _Entree('/gestion/commissions', 'Commissions', Icons.payments_outlined, 'Relevés mensuels : calcul, validation, paiement',
        adminSeulement: true),
  ]),
  _Section('Fidélité', [
    _Entree('/gestion/recompenses', 'Récompenses', Icons.redeem_outlined, 'Primes et points ; validation des montants élevés'),
    _Entree('/gestion/promotions', 'Promotions', Icons.campaign_outlined, 'Règles de promotion et budgets'),
    _Entree('/gestion/niveaux', 'Niveaux', Icons.military_tech_outlined, 'Grille des niveaux, plafonds et règles Yango',
        adminSeulement: true),
  ]),
  _Section('Pilotage', [
    _Entree('/gestion/tableau-de-bord', 'Tableau de bord', Icons.insights_rounded, 'Encours, recouvrement et retards',
        adminSeulement: true),
    _Entree('/gestion/yango', 'Intégration Yango', Icons.sync_alt_rounded, 'Synchronisations et opérations à vérifier',
        adminSeulement: true),
  ]),
];

String _role(Session? s) {
  if (s == null) return '';
  if (s.estAdmin) return 'Administrateur';
  if (s.roles.contains('SUPERVISEUR')) return 'Superviseur';
  return 'Gestionnaire';
}

/// Coquille du back-office : barre latérale par domaine (repliée en icônes sur écran moyen, tiroir sur téléphone),
/// compte connecté en bas, en-tête de page avec titre et description.
class CoquilleGestion extends ConsumerWidget {
  const CoquilleGestion({super.key, required this.child, required this.chemin});

  final Widget child;
  final String chemin;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final Session? session = ref.watch(sessionProvider).valueOrNull;
    final admin = session?.estAdmin ?? false;
    final sections = [
      for (final s in _sections)
        _Section(s.titre, [for (final e in s.entrees) if (!e.adminSeulement || admin) e]),
    ].where((s) => s.entrees.isNotEmpty).toList();
    final courante = [for (final s in sections) ...s.entrees].where((e) => chemin.startsWith(e.chemin)).firstOrNull;
    final largeur = MediaQuery.sizeOf(context).width;
    final mobile = ref.watch(configProvider).codeAcces;
    void sortir() => mobile
        ? context.push('/reglages')
        : ref.read(authControllerProvider.notifier).deconnecter();

    final detail = courante != null && chemin.length > courante.chemin.length;
    final entete = _EnTete(
      titre: courante?.libelle ?? 'Back-office',
      description: detail ? 'Détail' : courante?.description,
      retour: detail ? () => context.go(courante.chemin) : null,
    );

    if (largeur < 900) {
      return Scaffold(
        appBar: AppBar(
          title: Text(courante?.libelle ?? 'Back-office', style: const TextStyle(fontWeight: FontWeight.w800)),
          actions: [
            IconButton(
              key: Key(mobile ? 'entete-reglages' : 'entete-deconnexion'),
              tooltip: mobile ? 'Réglages' : 'Se déconnecter',
              icon: Icon(mobile ? Icons.settings_outlined : Icons.logout_rounded),
              onPressed: sortir,
            ),
          ],
        ),
        drawer: Drawer(
          child: _Navigation(
            sections: sections,
            courante: courante,
            replie: false,
            session: session,
            mobile: mobile,
            onSortir: sortir,
            onChoisir: (e) {
              Navigator.pop(context);
              context.go(e.chemin);
            },
          ),
        ),
        body: child,
      );
    }
    final replie = largeur < 1200;
    return Scaffold(
      body: Row(children: [
        _Navigation(
          sections: sections,
          courante: courante,
          replie: replie,
          session: session,
          mobile: mobile,
          onSortir: sortir,
          onChoisir: (e) => context.go(e.chemin),
        ),
        Expanded(
          child: Column(children: [
            entete,
            Expanded(child: child),
          ]),
        ),
      ]),
    );
  }
}

class _EnTete extends StatelessWidget {
  const _EnTete({required this.titre, this.description, this.retour});

  final String titre;
  final String? description;
  final VoidCallback? retour;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.fromLTRB(28, 24, 28, 14),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1280),
          child: Row(children: [
            if (retour != null) ...[
              IconButton.filledTonal(
                tooltip: 'Retour à la liste',
                onPressed: retour,
                icon: const Icon(Icons.arrow_back_rounded),
              ),
              const SizedBox(width: 12),
            ],
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(titre, style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800)),
                if (description != null)
                  Padding(
                    padding: const EdgeInsets.only(top: 2),
                    child: Text(description!,
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
                  ),
              ]),
            ),
          ]),
        ),
      ),
    );
  }
}

class _Navigation extends StatelessWidget {
  const _Navigation({
    required this.sections,
    required this.courante,
    required this.replie,
    required this.session,
    required this.mobile,
    required this.onChoisir,
    required this.onSortir,
  });

  final List<_Section> sections;
  final _Entree? courante;
  final bool replie;
  final Session? session;
  final bool mobile;
  final ValueChanged<_Entree> onChoisir;
  final VoidCallback onSortir;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      width: replie ? 84 : 264,
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        border: Border(right: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5))),
      ),
      child: SafeArea(
        child: Column(children: [
          // Marque
          Padding(
            padding: EdgeInsets.fromLTRB(replie ? 0 : 20, 20, replie ? 0 : 20, 12),
            child: Row(mainAxisAlignment: replie ? MainAxisAlignment.center : MainAxisAlignment.start, children: [
              Image.asset('assets/images/logo_tmk_detoure.png', width: 40, height: 40),
              if (!replie) ...[
                const SizedBox(width: 12),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text('Partenaire',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w900)),
                    Text('Back-office Yango',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
                  ]),
                ),
              ],
            ]),
          ),
          Expanded(
            child: ListView(padding: EdgeInsets.symmetric(horizontal: replie ? 12 : 14, vertical: 4), children: [
              for (final s in sections) ...[
                if (replie)
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 8),
                    child: Divider(height: 1, color: scheme.outlineVariant.withValues(alpha: 0.6)),
                  )
                else
                  Padding(
                    padding: const EdgeInsets.fromLTRB(12, 12, 12, 4),
                    child: Text(s.titre.toUpperCase(),
                        style: theme.textTheme.labelSmall?.copyWith(
                            letterSpacing: 1.2, fontWeight: FontWeight.w800, color: scheme.onSurfaceVariant)),
                  ),
                for (final e in s.entrees)
                  _ElementNavigation(entree: e, choisie: e == courante, replie: replie, onTap: () => onChoisir(e)),
              ],
            ]),
          ),
          _Compte(session: session, replie: replie, mobile: mobile, onSortir: onSortir),
        ]),
      ),
    );
  }
}

class _ElementNavigation extends StatelessWidget {
  const _ElementNavigation({required this.entree, required this.choisie, required this.replie, required this.onTap});

  final _Entree entree;
  final bool choisie;
  final bool replie;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final couleur = choisie ? scheme.onPrimaryContainer : scheme.onSurfaceVariant;
    final element = Material(
      color: choisie ? scheme.primaryContainer : Colors.transparent,
      borderRadius: BorderRadius.circular(12),
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onTap,
        hoverColor: scheme.primaryContainer.withValues(alpha: 0.35),
        child: Padding(
          padding: EdgeInsets.symmetric(horizontal: replie ? 0 : 12, vertical: 9),
          child: Row(mainAxisAlignment: replie ? MainAxisAlignment.center : MainAxisAlignment.start, children: [
            Icon(entree.icone, size: 22, color: couleur),
            if (!replie) ...[
              const SizedBox(width: 12),
              Expanded(
                child: Text(entree.libelle,
                    style: theme.textTheme.labelLarge?.copyWith(
                        fontWeight: choisie ? FontWeight.w800 : FontWeight.w600, color: couleur)),
              ),
            ],
          ]),
        ),
      ),
    );
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 1),
      child: replie ? Tooltip(message: entree.libelle, child: element) : element,
    );
  }
}

class _Compte extends StatelessWidget {
  const _Compte({required this.session, required this.replie, required this.mobile, required this.onSortir});

  final Session? session;
  final bool replie;
  final bool mobile;
  final VoidCallback onSortir;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final nom = session?.nom ?? '';
    final mots = nom.trim().split(RegExp(r'\s+')).where((m) => m.isNotEmpty).toList();
    final initiales = mots.isEmpty
        ? '?'
        : (mots.first.characters.first + (mots.length > 1 ? mots.last.characters.first : '')).toUpperCase();
    final bouton = IconButton(
      key: Key(mobile ? 'entete-reglages' : 'entete-deconnexion'),
      tooltip: mobile ? 'Réglages' : 'Se déconnecter',
      onPressed: onSortir,
      icon: Icon(mobile ? Icons.settings_outlined : Icons.logout_rounded, color: scheme.onSurfaceVariant),
    );
    final avatar = CircleAvatar(
      radius: 18,
      backgroundColor: scheme.primaryContainer,
      child: Text(initiales,
          style: TextStyle(fontWeight: FontWeight.w800, fontSize: 13, color: scheme.onPrimaryContainer)),
    );
    return Container(
      margin: const EdgeInsets.all(12),
      padding: EdgeInsets.symmetric(horizontal: replie ? 0 : 10, vertical: 8),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLow,
        borderRadius: BorderRadius.circular(14),
      ),
      child: replie
          ? Column(children: [Tooltip(message: nom, child: avatar), bouton])
          : Row(children: [
              avatar,
              const SizedBox(width: 10),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(nom,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w800)),
                  Text(_role(session), style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
                ]),
              ),
              bouton,
            ]),
    );
  }
}
