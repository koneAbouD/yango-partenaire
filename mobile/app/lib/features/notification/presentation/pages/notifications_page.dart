import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/notification.dart';
import '../providers/notification_providers.dart';

/// Thème d'une notification, pour les filtres de la page.
enum ThemeNotification {
  toutes('Toutes'),
  argent('Argent'),
  echeances('Échéances'),
  vehicule('Véhicule'),
  compte('Compte');

  const ThemeNotification(this.libelle);

  final String libelle;
}

/// Présentation d'un gabarit : icône, teinte, thème, sens du montant et écran à ouvrir.
class StyleNotification {
  const StyleNotification(this.icone, this.teinte, this.theme, {this.signe = '', this.route});

  final IconData icone;
  final MaterialColor teinte;
  final ThemeNotification theme;

  /// « + » pour un gain, « − » pour un prélèvement, vide sinon.
  final String signe;

  /// Écran ouvert au toucher (`{ref}` remplacé par la référence de la notification).
  final String? route;

  static StyleNotification de(String gabarit) => switch (gabarit) {
        'RECHARGE_EFFECTUEE' => const StyleNotification(Icons.bolt_rounded, Colors.green, ThemeNotification.argent,
            route: '/chauffeur/avances/{ref}'),
        'RECHARGE_REFUSEE' => const StyleNotification(Icons.block_rounded, Colors.red, ThemeNotification.argent,
            route: '/chauffeur/avances/{ref}'),
        'RECOMPENSE_VERSEE' => const StyleNotification(Icons.redeem_rounded, Colors.green, ThemeNotification.argent,
            signe: '+', route: '/chauffeur/fidelite'),
        'RETENUE_EFFECTUEE' => const StyleNotification(Icons.sync_alt_rounded, Colors.blue, ThemeNotification.echeances,
            signe: '−', route: '/chauffeur/historique'),
        'RELANCE_J' || 'RELANCE_J_MOINS_1' => const StyleNotification(
            Icons.schedule_rounded, Colors.orange, ThemeNotification.echeances,
            route: '/chauffeur/rembourser'),
        'NIVEAU_CHANGE' => const StyleNotification(Icons.military_tech_rounded, Colors.amber, ThemeNotification.compte,
            route: '/chauffeur/fidelite'),
        'CONNEXION_NOUVELLE' => const StyleNotification(Icons.shield_outlined, Colors.deepPurple, ThemeNotification.compte),
        'RELEVE_DISPONIBLE' => const StyleNotification(Icons.receipt_long_rounded, Colors.teal, ThemeNotification.argent),
        _ when gabarit.startsWith('VEHICULE_') => const StyleNotification(
            Icons.directions_car_rounded, Colors.blueGrey, ThemeNotification.vehicule,
            route: '/chauffeur/vehicule'),
        _ when gabarit.startsWith('RELANCE') => const StyleNotification(
            Icons.schedule_rounded, Colors.orange, ThemeNotification.echeances,
            route: '/chauffeur/rembourser'),
        _ => const StyleNotification(Icons.notifications_rounded, Colors.grey, ThemeNotification.compte),
      };

  /// Écran à ouvrir pour [n], ou `null` (pas d'écran lié, ou référence manquante).
  String? routePour(NotificationPartenaire n) {
    final r = route;
    if (r == null) return null;
    if (!r.contains('{ref}')) return r;
    return n.reference == null ? null : r.replaceAll('{ref}', Uri.encodeComponent(n.reference!));
  }
}

/// Premier montant du texte (« 12 500 FCFA »), tel qu'écrit.
String? montantDe(String texte) =>
    RegExp(r'\d[\d\s  ]*\s?FCFA').firstMatch(texte)?.group(0)?.replaceAll(RegExp(r'\s+(?=FCFA)'), ' ');

/// « Aujourd'hui », « Hier », sinon « lundi 30 novembre » (année ajoutée si ce n'est pas l'année en cours).
String libelleJour(DateTime jour, DateTime maintenant) {
  final j = DateTime(jour.year, jour.month, jour.day);
  final a = DateTime(maintenant.year, maintenant.month, maintenant.day);
  final ecart = a.difference(j).inDays;
  if (ecart == 0) return 'Aujourd\'hui';
  if (ecart == 1) return 'Hier';
  return DateFormat(j.year == a.year ? 'EEEE d MMMM' : 'EEEE d MMMM y', 'fr').format(j);
}

/// Notifications reçues par le chauffeur, regroupées par jour, filtrables par thème ; chacune ouvre l'écran
/// qu'elle concerne (suivi de l'avance, remboursement, fidélité, véhicule).
class NotificationsPage extends ConsumerStatefulWidget {
  const NotificationsPage({super.key});

  @override
  ConsumerState<NotificationsPage> createState() => _NotificationsPageState();
}

class _NotificationsPageState extends ConsumerState<NotificationsPage> {
  ThemeNotification _filtre = ThemeNotification.toutes;

  @override
  Widget build(BuildContext context) {
    final notifications = ref.watch(mesNotificationsProvider);
    final bas = 24 + MediaQuery.paddingOf(context).bottom;
    return Scaffold(
      appBar: const AppHeader(title: 'Notifications'),
      body: Asynchrone(
        valeur: notifications,
        reessayer: () => ref.invalidate(mesNotificationsProvider),
        donnees: (toutes) {
          final triees = [...toutes]..sort((a, b) => b.creeLe.compareTo(a.creeLe));
          final presents = {for (final n in triees) StyleNotification.de(n.gabarit).theme};
          final liste = _filtre == ThemeNotification.toutes
              ? triees
              : triees.where((n) => StyleNotification.de(n.gabarit).theme == _filtre).toList();
          final maintenant = DateTime.now();
          final jours = <String, List<NotificationPartenaire>>{};
          for (final n in liste) {
            jours.putIfAbsent(libelleJour(n.creeLe.toLocal(), maintenant), () => []).add(n);
          }
          return RefreshIndicator(
            onRefresh: () => ref.refresh(mesNotificationsProvider.future),
            child: ListView(
              physics: const AlwaysScrollableScrollPhysics(),
              padding: EdgeInsets.fromLTRB(16, 4, 16, bas),
              children: [
                if (toutes.isEmpty)
                  const _Vide()
                else ...[
                  if (presents.length > 1) ...[
                    _Filtres(
                      options: [
                        ThemeNotification.toutes,
                        for (final t in ThemeNotification.values.skip(1))
                          if (presents.contains(t)) t,
                      ],
                      selection: _filtre,
                      onChanged: (t) => setState(() => _filtre = t),
                    ),
                    const SizedBox(height: 18),
                  ],
                  for (final MapEntry(key: jour, value: du) in jours.entries) ...[
                    TitreSection(jour),
                    CartePremium(
                      padding: EdgeInsets.zero,
                      child: Column(children: [
                        for (var i = 0; i < du.length; i++) ...[
                          if (i > 0)
                            Divider(
                              height: 1,
                              indent: 72,
                              endIndent: 16,
                              color: Theme.of(context).colorScheme.outlineVariant.withValues(alpha: 0.5),
                            ),
                          _Ligne(du[i]),
                        ],
                      ]),
                    ),
                    const SizedBox(height: 22),
                  ],
                ],
              ],
            ),
          );
        },
      ),
    );
  }
}

/// Une notification : pastille teintée, titre et heure, texte complet, montant mis en avant.
class _Ligne extends StatelessWidget {
  const _Ligne(this.n);

  final NotificationPartenaire n;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final style = StyleNotification.de(n.gabarit);
    final route = style.routePour(n);
    final montant = montantDe(n.contenu);
    final teinteMontant = switch (style.signe) {
      '+' => Colors.green.shade700,
      '−' => scheme.onSurface,
      _ => style.teinte == Colors.red ? Colors.red.shade700 : scheme.onSurface,
    };
    final contenu = Padding(
      padding: const EdgeInsets.fromLTRB(16, 14, 14, 14),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Container(
          width: 42,
          height: 42,
          decoration: BoxDecoration(color: style.teinte.shade50, borderRadius: BorderRadius.circular(13)),
          child: Icon(style.icone, size: 22, color: style.teinte.shade700),
        ),
        const SizedBox(width: 14),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Expanded(
                child: Text(n.titre,
                    style: theme.textTheme.titleSmall?.copyWith(fontSize: 15, fontWeight: FontWeight.w700)),
              ),
              const SizedBox(width: 8),
              Text(DateFormat('HH:mm', 'fr').format(n.creeLe.toLocal()),
                  style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
            ]),
            const SizedBox(height: 3),
            Text(n.contenu,
                style: theme.textTheme.bodySmall?.copyWith(height: 1.4, color: scheme.onSurfaceVariant)),
            if (montant != null || route != null) ...[
              const SizedBox(height: 8),
              Row(children: [
                if (montant != null)
                  Text('${style.signe.isEmpty ? '' : '${style.signe} '}$montant',
                      key: Key('montant-${n.id}'),
                      style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800, color: teinteMontant)),
                const Spacer(),
                if (route != null)
                  Row(mainAxisSize: MainAxisSize.min, children: [
                    Text('Voir', style: theme.textTheme.labelMedium?.copyWith(fontWeight: FontWeight.w700)),
                    const Icon(Icons.chevron_right_rounded, size: 18),
                  ]),
              ]),
            ],
          ]),
        ),
      ]),
    );
    if (route == null) return contenu;
    return InkWell(key: Key('notification-${n.id}'), onTap: () => context.push(route), child: contenu);
  }
}

/// Filtres par thème, en pastilles défilant horizontalement.
class _Filtres extends StatelessWidget {
  const _Filtres({required this.options, required this.selection, required this.onChanged});

  final List<ThemeNotification> options;
  final ThemeNotification selection;
  final ValueChanged<ThemeNotification> onChanged;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Row(children: [
        for (final t in options)
          Padding(
            padding: const EdgeInsets.only(right: 8),
            child: ChoiceChip(
              key: Key('filtre-${t.name}'),
              label: Text(t.libelle),
              selected: t == selection,
              showCheckmark: false,
              labelStyle: TextStyle(
                fontWeight: t == selection ? FontWeight.w800 : FontWeight.w600,
                color: t == selection ? scheme.onPrimaryContainer : scheme.onSurface,
              ),
              selectedColor: scheme.primaryContainer,
              backgroundColor: scheme.surfaceContainerLowest,
              side: BorderSide(color: t == selection ? scheme.primary : scheme.outlineVariant.withValues(alpha: 0.6)),
              shape: const StadiumBorder(),
              onSelected: (_) => onChanged(t),
            ),
          ),
      ]),
    );
  }
}

/// Aucune notification : une invitation plutôt qu'une page blanche.
class _Vide extends StatelessWidget {
  const _Vide();

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.only(top: 64),
      child: Column(children: [
        Container(
          width: 88,
          height: 88,
          decoration: BoxDecoration(color: scheme.primaryContainer, shape: BoxShape.circle),
          child: Icon(Icons.notifications_none_rounded, size: 44, color: scheme.onPrimaryContainer),
        ),
        const SizedBox(height: 20),
        Text('Aucune notification',
            style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
        const SizedBox(height: 6),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 24),
          child: Text(
            'Recharges, échéances, primes et changements de véhicule s\'afficheront ici.',
            textAlign: TextAlign.center,
            style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
          ),
        ),
      ]),
    );
  }
}
