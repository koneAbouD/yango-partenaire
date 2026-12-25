import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/providers/core_providers.dart';
import '../../core/theme/app_theme.dart';
import '../../features/aujourdhui/presentation/providers/aujourdhui_providers.dart';
import '../../features/auth/domain/entities/session.dart';
import '../../features/auth/presentation/providers/auth_controller.dart';
import 'recherche_globale.dart';

/// Page du back-office, rangée dans un domaine (onglet de ce domaine).
class PageGestion {
  const PageGestion(this.chemin, this.libelle, this.description,
      {this.adminSeulement = false, this.gestionnaires = false});

  final String chemin;
  final String libelle;
  final String description;
  final bool adminSeulement;

  /// Fermée aux superviseurs.
  final bool gestionnaires;
}

/// Domaine de la navigation : une entrée de la barre latérale, ses pages en onglets.
class DomaineGestion {
  const DomaineGestion(this.code, this.libelle, this.icone, this.iconeChoisie, this.pages);

  final String code;
  final String libelle;
  final IconData icone;
  final IconData iconeChoisie;
  final List<PageGestion> pages;
}

/// Hauteur, depuis le haut de l'écran, de l'axe commun au logo du menu et au titre de la page (grand écran).
const double ligneTitreGestion = 44;

const domainesGestion = [
  DomaineGestion('aujourdhui', 'Aujourd\'hui', Icons.wb_sunny_outlined, Icons.wb_sunny_rounded, [
    PageGestion('/gestion/aujourdhui', 'À traiter', 'Ce qui attend une décision'),
    PageGestion('/gestion/connexions', 'Connexions', 'Connexions sur un nouveau téléphone à confirmer'),
    PageGestion('/gestion/numeros', 'Numéros', 'Changements de numéro à vérifier par téléphone',
        gestionnaires: true),
    PageGestion('/gestion/alertes', 'Alertes', 'Ce qui demande votre attention'),
  ]),
  DomaineGestion('credit', 'Crédit', Icons.bolt_outlined, Icons.bolt_rounded, [
    PageGestion('/gestion/avances', 'Avances', 'Demandes à valider, recharges en cours et en échec'),
    PageGestion('/gestion/recouvrement', 'Recouvrement', 'Dettes en retard : relancer, encaisser, contentieux'),
  ]),
  DomaineGestion('parc', 'Parc', Icons.people_alt_outlined, Icons.people_alt_rounded, [
    PageGestion('/gestion/chauffeurs', 'Chauffeurs', 'Fiches, situation de crédit et historique'),
    PageGestion('/gestion/vehicules', 'Véhicules', 'Parc Yango : recherche par plaque, chauffeurs liés, ajout'),
  ]),
  DomaineGestion('prospection', 'Prospection', Icons.how_to_reg_outlined, Icons.how_to_reg_rounded, [
    PageGestion('/gestion/inscriptions', 'Inscriptions', 'Chauffeurs et véhicules des prospecteurs'),
    PageGestion('/gestion/prospecteurs', 'Prospecteurs', 'Équipe terrain et comptes de connexion', adminSeulement: true),
    PageGestion('/gestion/commissions', 'Commissions', 'Relevés mensuels : calcul, validation, paiement',
        adminSeulement: true),
  ]),
  DomaineGestion('fidelite', 'Fidélité', Icons.redeem_outlined, Icons.redeem_rounded, [
    PageGestion('/gestion/recompenses', 'Récompenses', 'Primes et points ; validation des montants élevés'),
    PageGestion('/gestion/promotions', 'Promotions', 'Règles de promotion et budgets'),
    PageGestion('/gestion/niveaux', 'Niveaux', 'Grille des niveaux, plafonds et règles Yango', adminSeulement: true),
  ]),
  DomaineGestion('pilotage', 'Pilotage', Icons.insights_outlined, Icons.insights_rounded, [
    PageGestion('/gestion/tableau-de-bord', 'Tableau de bord', 'Encours, recouvrement et retards', adminSeulement: true),
    PageGestion('/gestion/yango', 'Intégration Yango', 'Synchronisations et opérations à vérifier',
        adminSeulement: true),
  ]),
];

/// Domaines et pages visibles pour ce compte.
List<DomaineGestion> domainesVisibles(Session? session) {
  final admin = session?.estAdmin ?? false;
  final gestionnaire = session?.estGestionnaire ?? false;
  return [
    for (final d in domainesGestion)
      DomaineGestion(d.code, d.libelle, d.icone, d.iconeChoisie,
          [
        for (final p in d.pages)
          if ((!p.adminSeulement || admin) && (!p.gestionnaires || gestionnaire)) p
      ]),
  ].where((d) => d.pages.isNotEmpty).toList();
}

String _role(Session? s) {
  if (s == null) return '';
  if (s.estAdmin) return 'Administrateur';
  if (s.roles.contains('SUPERVISEUR')) return 'Superviseur';
  return 'Gestionnaire';
}

String _initiales(String nom) {
  final mots = nom.trim().split(RegExp(r'\s+')).where((m) => m.isNotEmpty).toList();
  if (mots.isEmpty) return '?';
  return (mots.first.characters.first + (mots.length > 1 ? mots.last.characters.first : '')).toUpperCase();
}

class _RechercheIntent extends Intent {
  const _RechercheIntent();
}

/// Coquille du back-office : barre latérale à six domaines (repliée en icônes sur écran moyen), onglets des pages
/// du domaine dans l'en-tête, barre d'onglets en bas sur téléphone, recherche globale (Ctrl K ou ⌘ K).
class CoquilleGestion extends ConsumerWidget {
  const CoquilleGestion({super.key, required this.child, required this.chemin});

  final Widget child;
  final String chemin;

  @override
  Widget build(BuildContext context, WidgetRef ref) => Theme(
        data: AppTheme.gestion(Theme.of(context).brightness),
        child: Builder(builder: (context) => _construire(context, ref)),
      );

  Widget _construire(BuildContext context, WidgetRef ref) {
    final Session? session = ref.watch(sessionProvider).valueOrNull;
    final domaines = domainesVisibles(session);
    final page = [for (final d in domaines) ...d.pages].where((p) => chemin.startsWith(p.chemin)).firstOrNull;
    final domaine = domaines.where((d) => d.pages.contains(page)).firstOrNull ?? domaines.first;
    final largeur = MediaQuery.sizeOf(context).width;
    final mobile = ref.watch(configProvider).codeAcces;
    void sortir() => mobile
        ? context.push('/reglages')
        : ref.read(authControllerProvider.notifier).deconnecter();
    void rechercher() => ouvrirRechercheGlobale(context, domaines);
    final detail = page != null && chemin.length > page.chemin.length;

    final Widget corps;
    if (largeur < 900) {
      corps = _Etroit(
        domaines: domaines,
        domaine: domaine,
        page: page,
        detail: detail,
        mobile: mobile,
        onSortir: sortir,
        onRechercher: rechercher,
        child: child,
      );
    } else {
      corps = Scaffold(
        body: Row(children: [
          _Navigation(
            domaines: domaines,
            domaine: domaine,
            replie: largeur < 1200,
            session: session,
            mobile: mobile,
            onSortir: sortir,
            onRechercher: rechercher,
          ),
          Expanded(
            child: Column(children: [
              _EnTete(domaine: domaine, page: page, detail: detail),
              Expanded(child: child),
            ]),
          ),
        ]),
      );
    }
    return Shortcuts(
      shortcuts: const {
        SingleActivator(LogicalKeyboardKey.keyK, control: true): _RechercheIntent(),
        SingleActivator(LogicalKeyboardKey.keyK, meta: true): _RechercheIntent(),
      },
      child: Actions(
        actions: {_RechercheIntent: CallbackAction<_RechercheIntent>(onInvoke: (_) => rechercher())},
        child: Focus(autofocus: true, child: corps),
      ),
    );
  }
}

/// En-tête du contenu : titre de la page (ou retour depuis un détail), onglets du domaine.
class _EnTete extends StatelessWidget {
  const _EnTete({required this.domaine, required this.page, required this.detail});

  final DomaineGestion domaine;
  final PageGestion? page;
  final bool detail;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final p = page;
    return Padding(
      padding: const EdgeInsets.fromLTRB(28, ligneTitreGestion - 16, 28, 12),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1280),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(children: [
              if (detail && p != null) ...[
                IconButton(
                  tooltip: 'Retour à la liste',
                  onPressed: () => context.go(p.chemin),
                  icon: const Icon(Icons.arrow_back_rounded),
                ),
                const SizedBox(width: 6),
              ],
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(detail ? (p?.libelle ?? domaine.libelle) : domaine.libelle,
                      style: theme.textTheme.headlineSmall),
                  if (p != null)
                    Padding(
                      padding: const EdgeInsets.only(top: 2),
                      child: Text(detail ? 'Détail' : p.description,
                          style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
                    ),
                ]),
              ),
            ]),
            if (!detail && domaine.pages.length > 1) ...[
              const SizedBox(height: 14),
              _Onglets(domaine: domaine, page: page),
            ],
          ]),
        ),
      ),
    );
  }
}

/// Onglets des pages d'un domaine, soulignés à la page courante.
class _Onglets extends StatelessWidget {
  const _Onglets({required this.domaine, required this.page});

  final DomaineGestion domaine;
  final PageGestion? page;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Row(children: [
        for (final p in domaine.pages)
          Padding(
            padding: const EdgeInsets.only(right: 4),
            child: InkWell(
              key: Key('onglet-${p.chemin}'),
              borderRadius: BorderRadius.circular(8),
              onTap: () => context.go(p.chemin),
              child: AnimatedContainer(
                duration: const Duration(milliseconds: 160),
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                decoration: BoxDecoration(
                  color: p == page ? scheme.surface : Colors.transparent,
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(color: p == page ? scheme.outlineVariant : Colors.transparent),
                ),
                child: Text(p.libelle,
                    style: theme.textTheme.labelLarge?.copyWith(
                        fontWeight: p == page ? FontWeight.w700 : FontWeight.w500,
                        color: p == page ? scheme.onSurface : scheme.onSurfaceVariant)),
              ),
            ),
          ),
      ]),
    );
  }
}

/// Pastille de compte d'éléments à traiter.
class _Pastille extends StatelessWidget {
  const _Pastille(this.nombre);

  final int nombre;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 1),
      decoration: BoxDecoration(color: AppTheme.jauneYango, borderRadius: BorderRadius.circular(10)),
      child: Text(nombre > 99 ? '99+' : '$nombre',
          style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: Color(0xFF1A1A18))),
    );
  }
}

class _Navigation extends ConsumerWidget {
  const _Navigation({
    required this.domaines,
    required this.domaine,
    required this.replie,
    required this.session,
    required this.mobile,
    required this.onSortir,
    required this.onRechercher,
  });

  final List<DomaineGestion> domaines;
  final DomaineGestion domaine;
  final bool replie;
  final Session? session;
  final bool mobile;
  final VoidCallback onSortir;
  final VoidCallback onRechercher;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      width: replie ? 76 : 256,
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLow,
        border: Border(right: BorderSide(color: scheme.outlineVariant)),
      ),
      child: SafeArea(
        child: Column(children: [
          Padding(
            // Logo centré sur la ligne du titre de la page (« Aujourd'hui »).
            padding: EdgeInsets.fromLTRB(replie ? 0 : 14, ligneTitreGestion - (replie ? 30 : 36), replie ? 0 : 14, 12),
            child: Row(mainAxisAlignment: replie ? MainAxisAlignment.center : MainAxisAlignment.start, children: [
              Image.asset('assets/images/logo_tmk_detoure.png', width: replie ? 60 : 72, height: replie ? 60 : 72),
              if (!replie) ...[
                const SizedBox(width: 10),
                Expanded(
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    alignment: Alignment.centerLeft,
                    child: Text('Partenaire',
                        maxLines: 1,
                        style: theme.textTheme.headlineSmall
                            ?.copyWith(fontSize: 27, fontWeight: FontWeight.w900, letterSpacing: -0.3)),
                  ),
                ),
              ],
            ]),
          ),
          Padding(
            padding: EdgeInsets.symmetric(horizontal: replie ? 12 : 12),
            child: _BoutonRecherche(replie: replie, onTap: onRechercher),
          ),
          const SizedBox(height: 14),
          Expanded(
            child: ListView(padding: const EdgeInsets.symmetric(horizontal: 12), children: [
              for (final d in domaines)
                _ElementNavigation(
                  domaine: d,
                  choisi: d == domaine,
                  replie: replie,
                  compteur: ref.watch(compteurDomaineProvider(d.code)),
                  onTap: () => context.go(d.pages.first.chemin),
                ),
            ]),
          ),
          _Compte(session: session, replie: replie, mobile: mobile, onSortir: onSortir),
        ]),
      ),
    );
  }
}

class _BoutonRecherche extends StatelessWidget {
  const _BoutonRecherche({required this.replie, required this.onTap});

  final bool replie;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    if (replie) {
      return IconButton(
        key: const Key('recherche-globale'),
        tooltip: 'Rechercher (Ctrl K)',
        onPressed: onTap,
        icon: const Icon(Icons.search_rounded),
      );
    }
    return Material(
      color: scheme.surface,
      shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(10), side: BorderSide(color: scheme.outlineVariant)),
      child: InkWell(
        key: const Key('recherche-globale'),
        borderRadius: BorderRadius.circular(10),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 9),
          child: Row(children: [
            Icon(Icons.search_rounded, size: 18, color: scheme.onSurfaceVariant),
            const SizedBox(width: 8),
            Expanded(
              child: Text('Rechercher',
                  style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
            ),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
              decoration: BoxDecoration(
                  border: Border.all(color: scheme.outlineVariant), borderRadius: BorderRadius.circular(4)),
              child: Text('Ctrl K', style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
            ),
          ]),
        ),
      ),
    );
  }
}

class _ElementNavigation extends StatelessWidget {
  const _ElementNavigation({
    required this.domaine,
    required this.choisi,
    required this.replie,
    required this.compteur,
    required this.onTap,
  });

  final DomaineGestion domaine;
  final bool choisi;
  final bool replie;
  final int compteur;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final couleur = choisi ? scheme.onSurface : scheme.onSurfaceVariant;
    final icone = Icon(choisi ? domaine.iconeChoisie : domaine.icone, size: 21, color: couleur);
    final element = Material(
      color: choisi ? scheme.surfaceContainerHighest : Colors.transparent,
      borderRadius: BorderRadius.circular(10),
      child: InkWell(
        key: Key('nav-${domaine.code}'),
        borderRadius: BorderRadius.circular(10),
        onTap: onTap,
        child: Padding(
          padding: EdgeInsets.symmetric(horizontal: replie ? 0 : 12, vertical: 12),
          child: replie
              ? Center(
                  child: compteur > 0
                      ? Badge(
                          backgroundColor: AppTheme.jauneYango,
                          textColor: const Color(0xFF1A1A18),
                          label: Text(compteur > 99 ? '99+' : '$compteur'),
                          child: icone)
                      : icone)
              : Row(children: [
                  icone,
                  const SizedBox(width: 12),
                  Expanded(
                    child: Text(domaine.libelle,
                        style: theme.textTheme.labelLarge?.copyWith(
                            fontWeight: choisi ? FontWeight.w700 : FontWeight.w500, color: couleur)),
                  ),
                  if (compteur > 0) _Pastille(compteur),
                ]),
        ),
      ),
    );
    return Padding(
      // Écart entre deux domaines du menu.
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: replie ? Tooltip(message: domaine.libelle, child: element) : element,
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
    final bouton = IconButton(
      key: Key(mobile ? 'entete-reglages' : 'entete-deconnexion'),
      tooltip: mobile ? 'Réglages' : 'Se déconnecter',
      onPressed: onSortir,
      icon: Icon(mobile ? Icons.settings_outlined : Icons.logout_rounded, size: 20),
    );
    final avatar = CircleAvatar(
      radius: 16,
      backgroundColor: scheme.surfaceContainerHighest,
      child: Text(_initiales(nom), style: TextStyle(fontWeight: FontWeight.w700, fontSize: 12, color: scheme.onSurface)),
    );
    return Container(
      padding: EdgeInsets.symmetric(horizontal: replie ? 0 : 12, vertical: 10),
      decoration: BoxDecoration(border: Border(top: BorderSide(color: scheme.outlineVariant))),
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
                      style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w700)),
                  Text(_role(session), style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
                ]),
              ),
              bouton,
            ]),
    );
  }
}

/// Téléphone et petite fenêtre : barre du haut (titre, recherche, compte), onglets du domaine, barre d'onglets
/// en bas — quatre domaines et « Plus » au-delà de cinq.
class _Etroit extends ConsumerWidget {
  const _Etroit({
    required this.domaines,
    required this.domaine,
    required this.page,
    required this.detail,
    required this.mobile,
    required this.onSortir,
    required this.onRechercher,
    required this.child,
  });

  final List<DomaineGestion> domaines;
  final DomaineGestion domaine;
  final PageGestion? page;
  final bool detail;
  final bool mobile;
  final VoidCallback onSortir;
  final VoidCallback onRechercher;
  final Widget child;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final directs = domaines.length > 5 ? domaines.take(4).toList() : domaines;
    final autres = domaines.skip(directs.length).toList();
    final indice = directs.indexOf(domaine);
    Widget icone(DomaineGestion d, IconData i) {
      final n = ref.watch(compteurDomaineProvider(d.code));
      return n > 0
          ? Badge(
              backgroundColor: AppTheme.jauneYango,
              textColor: const Color(0xFF1A1A18),
              label: Text(n > 99 ? '99+' : '$n'),
              child: Icon(i))
          : Icon(i);
    }

    final p = page;
    return Scaffold(
      appBar: AppBar(
        leading: detail && p != null
            ? IconButton(
                tooltip: 'Retour à la liste', onPressed: () => context.go(p.chemin), icon: const Icon(Icons.arrow_back))
            : null,
        title: Text(detail ? (p?.libelle ?? domaine.libelle) : domaine.libelle),
        actions: [
          IconButton(
              key: const Key('recherche-globale'),
              tooltip: 'Rechercher',
              onPressed: onRechercher,
              icon: const Icon(Icons.search_rounded)),
          IconButton(
            key: Key(mobile ? 'entete-reglages' : 'entete-deconnexion'),
            tooltip: mobile ? 'Réglages' : 'Se déconnecter',
            icon: Icon(mobile ? Icons.settings_outlined : Icons.logout_rounded),
            onPressed: onSortir,
          ),
        ],
        bottom: !detail && domaine.pages.length > 1
            ? PreferredSize(
                preferredSize: const Size.fromHeight(52),
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(12, 0, 12, 8),
                  child: Align(alignment: Alignment.centerLeft, child: _Onglets(domaine: domaine, page: page)),
                ),
              )
            : null,
      ),
      body: child,
      bottomNavigationBar: NavigationBar(
        selectedIndex: indice < 0 ? directs.length : indice,
        onDestinationSelected: (i) {
          if (i < directs.length) {
            context.go(directs[i].pages.first.chemin);
            return;
          }
          showModalBottomSheet<void>(
            context: context,
            builder: (feuille) => SafeArea(
              child: Column(mainAxisSize: MainAxisSize.min, children: [
                for (final d in autres)
                  ListTile(
                    leading: Icon(d.icone),
                    title: Text(d.libelle),
                    onTap: () {
                      Navigator.pop(feuille);
                      context.go(d.pages.first.chemin);
                    },
                  ),
              ]),
            ),
          );
        },
        destinations: [
          for (final d in directs)
            NavigationDestination(icon: icone(d, d.icone), selectedIcon: icone(d, d.iconeChoisie), label: d.libelle),
          if (autres.isNotEmpty)
            const NavigationDestination(icon: Icon(Icons.more_horiz_rounded), label: 'Plus'),
        ],
      ),
    );
  }
}
