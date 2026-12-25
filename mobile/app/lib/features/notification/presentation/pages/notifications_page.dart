import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../../core/widgets/actions.dart';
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

/// Présentation d'un gabarit : icône, teinte, thème et écran à ouvrir.
class StyleNotification {
  const StyleNotification(this.icone, this.theme, {this.teinte, this.route});

  final IconData icone;
  final ThemeNotification theme;

  /// Réservée à ce qui compte : vert pour l'argent reçu, orange pour une échéance, rouge pour un refus.
  /// `null` : pastille neutre.
  final MaterialColor? teinte;

  /// Écran ouvert au toucher (`{ref}` remplacé par la référence de la notification).
  final String? route;

  static StyleNotification de(String gabarit) => switch (gabarit) {
        'RECHARGE_EFFECTUEE' => const StyleNotification(Icons.bolt_rounded, ThemeNotification.argent,
            teinte: Colors.green, route: '/chauffeur/avances/{ref}'),
        'RECHARGE_REFUSEE' => const StyleNotification(Icons.block_rounded, ThemeNotification.argent,
            teinte: Colors.red, route: '/chauffeur/avances/{ref}'),
        // Prime et niveau : sans écran lié tant que l'espace fidélité n'est pas ouvert aux chauffeurs.
        'RECOMPENSE_VERSEE' => const StyleNotification(Icons.redeem_rounded, ThemeNotification.argent,
            teinte: Colors.green),
        'RETENUE_EFFECTUEE' => const StyleNotification(Icons.sync_alt_rounded, ThemeNotification.echeances,
            route: '/chauffeur/historique'),
        'NIVEAU_CHANGE' => const StyleNotification(Icons.military_tech_rounded, ThemeNotification.compte),
        'CONNEXION_NOUVELLE' => const StyleNotification(Icons.shield_outlined, ThemeNotification.compte),
        'NUMERO_REFUSE' => const StyleNotification(Icons.phone_disabled_rounded, ThemeNotification.compte,
            teinte: Colors.red, route: '/chauffeur/numero'),
        'NUMERO_DEMANDE' => const StyleNotification(Icons.phone_iphone_rounded, ThemeNotification.compte,
            route: '/chauffeur/numero'),
        'NUMERO_CHANGE' => const StyleNotification(Icons.phone_iphone_rounded, ThemeNotification.compte),
        'RELEVE_DISPONIBLE' => const StyleNotification(Icons.receipt_long_rounded, ThemeNotification.argent),
        _ when gabarit.startsWith('VEHICULE_') => const StyleNotification(
            Icons.directions_car_rounded, ThemeNotification.vehicule,
            route: '/chauffeur/vehicule'),
        // Sans écran lié tant que le remboursement n'est pas ouvert aux chauffeurs.
        _ when gabarit.startsWith('RELANCE') => const StyleNotification(
            Icons.schedule_rounded, ThemeNotification.echeances,
            teinte: Colors.orange),
        _ => const StyleNotification(Icons.notifications_rounded, ThemeNotification.compte),
      };

  /// Écran à ouvrir pour [n], ou `null` (pas d'écran lié, ou référence manquante).
  String? routePour(NotificationPartenaire n) {
    final r = route;
    if (r == null) return null;
    if (!r.contains('{ref}')) return r;
    return n.reference == null ? null : r.replaceAll('{ref}', Uri.encodeComponent(n.reference!));
  }
}

/// Texte de la notification, son premier montant (« 12 500 FCFA ») mis en avant par [style] et insécable :
/// jamais « 12 » en fin de ligne et « 500 FCFA » à la suivante.
TextSpan texteAvecMontant(String texte, TextStyle style) {
  final montant = RegExp(r'\d[\d\s  ]*\s?FCFA').firstMatch(texte);
  if (montant == null) return TextSpan(text: texte);
  return TextSpan(children: [
    TextSpan(text: texte.substring(0, montant.start)),
    TextSpan(text: montant.group(0)!.replaceAll(RegExp(r'\s'), '\u00A0'), style: style),
    TextSpan(text: texte.substring(montant.end)),
  ]);
}

/// « Aujourd'hui », « Hier », sinon « lundi 30 novembre » (année ajoutée si ce n'est pas l'année en cours).
String libelleJour(DateTime jour, DateTime maintenant) {
  final j = DateTime(jour.year, jour.month, jour.day);
  final a = DateTime(maintenant.year, maintenant.month, maintenant.day);
  final ecart = a.difference(j).inDays;
  if (ecart == 0) return 'Aujourd\'hui';
  if (ecart == 1) return 'Hier';
  return DateFormat(j.year == a.year ? 'EEEE d MMMM' : 'EEEE d MMMM y', 'fr').format(j);
}

/// Notifications reçues par le chauffeur, regroupées par jour, filtrables par thème ; les nouvelles depuis la
/// dernière visite sont signalées, et chacune ouvre l'écran qu'elle concerne.
class NotificationsPage extends ConsumerStatefulWidget {
  const NotificationsPage({super.key});

  @override
  ConsumerState<NotificationsPage> createState() => _NotificationsPageState();
}

class _NotificationsPageState extends ConsumerState<NotificationsPage> {
  ThemeNotification _filtre = ThemeNotification.toutes;

  /// Retient la plus récente comme vue, pour la prochaine ouverture. Une liste vide compte aussi : la toute
  /// première notification sera alors signalée comme nouvelle.
  Future<void> _retenirVues(List<NotificationPartenaire> notifications) async {
    final compte = ref.read(compteNotificationsProvider);
    if (compte == null) return;
    final vues = ref.read(notificationsVuesProvider);
    // Le repère de cette visite doit être lu avant d'être remplacé.
    await ref.read(derniereVueProvider.future);
    final recente = notifications.fold(
        DateTime.utc(1970), (DateTime max, n) => n.creeLe.isAfter(max) ? n.creeLe : max);
    await vues.enregistrer(compte, recente);
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(mesNotificationsProvider, (_, valeur) {
      if (valeur is AsyncData<List<NotificationPartenaire>>) unawaited(_retenirVues(valeur.value));
    });
    final notifications = ref.watch(mesNotificationsProvider);
    final derniereVue = ref.watch(derniereVueProvider);
    final toutes = notifications.valueOrNull;
    return Scaffold(
      appBar: const AppHeader(title: 'Notifications'),
      // Une actualisation en échec garde la liste déjà affichée.
      body: toutes != null && !derniereVue.isLoading
          ? _contenu(toutes, derniereVue.valueOrNull)
          : notifications.hasError && !notifications.isLoading
              ? MessageErreur(
                  erreur: notifications.error!, reessayer: () => ref.invalidate(mesNotificationsProvider))
              : const _Chargement(),
    );
  }

  Widget _contenu(List<NotificationPartenaire> toutes, DateTime? derniereVue) {
    final triees = [...toutes]..sort((a, b) => b.creeLe.compareTo(a.creeLe));
    final presents = {for (final n in triees) StyleNotification.de(n.gabarit).theme};
    // Le thème choisi peut disparaître à l'actualisation : retour à « Toutes » plutôt qu'une page blanche.
    final filtre = presents.contains(_filtre) ? _filtre : ThemeNotification.toutes;
    final maintenant = DateTime.now();
    final parJour = <String, List<NotificationPartenaire>>{};
    for (final n in triees) {
      if (filtre != ThemeNotification.toutes && StyleNotification.de(n.gabarit).theme != filtre) continue;
      parJour.putIfAbsent(libelleJour(n.creeLe.toLocal(), maintenant), () => []).add(n);
    }
    final jours = parJour.entries.toList();
    return Column(children: [
      // Hors de la liste : les filtres restent sous la main pendant le défilement.
      if (presents.length > 1)
        _Filtres(
          options: [
            ThemeNotification.toutes,
            for (final t in ThemeNotification.values.skip(1))
              if (presents.contains(t)) t,
          ],
          selection: filtre,
          onChanged: (t) => setState(() => _filtre = t),
        ),
      Expanded(
        child: RefreshIndicator(
          onRefresh: () => executer(context, () => ref.refresh(mesNotificationsProvider.future)),
          child: ListView.builder(
            // Un nouveau filtre se lit depuis le début de sa liste.
            key: ValueKey(filtre),
            physics: const AlwaysScrollableScrollPhysics(),
            padding: EdgeInsets.fromLTRB(16, 12, 16, 8 + MediaQuery.paddingOf(context).bottom),
            itemCount: jours.isEmpty ? 1 : jours.length,
            itemBuilder: (context, i) {
              if (jours.isEmpty) return const _Vide();
              final MapEntry(key: jour, value: du) = jours[i];
              return Padding(
                padding: const EdgeInsets.only(bottom: 22),
                child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  TitreSection(jour),
                  CarteListe(children: [
                    for (final n in du)
                      _Ligne(n, nouvelle: derniereVue != null && n.creeLe.isAfter(derniereVue)),
                  ]),
                ]),
              );
            },
          ),
        ),
      ),
    ]);
  }
}

/// Une notification : pastille, titre et heure, texte avec son montant en gras. Un chevron annonce l'écran lié,
/// un point ce qui est nouveau.
class _Ligne extends StatelessWidget {
  const _Ligne(this.n, {required this.nouvelle});

  final NotificationPartenaire n;
  final bool nouvelle;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final style = StyleNotification.de(n.gabarit);
    final teinte = style.teinte;
    final route = style.routePour(n);
    final contenu = Padding(
      padding: const EdgeInsets.fromLTRB(16, 14, 12, 14),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Container(
          width: 40,
          height: 40,
          decoration: BoxDecoration(
            color: teinte?.shade50 ?? scheme.surfaceContainer,
            borderRadius: BorderRadius.circular(12),
          ),
          child: Icon(style.icone, size: 21, color: teinte?.shade800 ?? scheme.onSurfaceVariant),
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
              Padding(
                padding: const EdgeInsets.only(top: 2),
                child: Text(DateFormat('HH:mm', 'fr').format(n.creeLe.toLocal()),
                    style: theme.textTheme.labelMedium?.copyWith(color: scheme.onSurfaceVariant)),
              ),
              if (nouvelle)
                Padding(
                  padding: const EdgeInsets.only(left: 6, top: 6),
                  child: Semantics(
                    label: 'Nouvelle',
                    child: Container(
                      key: Key('nouvelle-${n.id}'),
                      width: 8,
                      height: 8,
                      decoration: BoxDecoration(color: scheme.error, shape: BoxShape.circle),
                    ),
                  ),
                ),
            ]),
            const SizedBox(height: 3),
            Text.rich(
              texteAvecMontant(
                n.contenu,
                // L'orange, trop clair pour du texte, reste à la pastille.
                TextStyle(
                  fontWeight: FontWeight.w700,
                  color: teinte == null || teinte == Colors.orange ? scheme.onSurface : teinte.shade800,
                ),
              ),
              style: theme.textTheme.bodyMedium?.copyWith(height: 1.4, color: scheme.onSurfaceVariant),
            ),
          ]),
        ),
        const SizedBox(width: 4),
        // Place gardée sans écran lié : les heures restent alignées d'une ligne à l'autre.
        SizedBox(
          width: 20,
          child: route == null
              ? null
              : Icon(Icons.chevron_right_rounded, size: 20, color: scheme.onSurfaceVariant.withValues(alpha: 0.7)),
        ),
      ]),
    );
    return MergeSemantics(
      child: route == null
          ? contenu
          : InkWell(key: Key('notification-${n.id}'), onTap: () => context.push(route), child: contenu),
    );
  }
}

/// Première ouverture : la forme de la liste à venir plutôt qu'un indicateur au milieu d'une page blanche.
class _Chargement extends StatelessWidget {
  const _Chargement();

  @override
  Widget build(BuildContext context) {
    final fond = Theme.of(context).colorScheme.surfaceContainerHigh;
    Widget barre(double largeur, double hauteur) => FractionallySizedBox(
          widthFactor: largeur,
          child: Container(
            height: hauteur,
            decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(hauteur / 2)),
          ),
        );
    return Semantics(
      label: 'Chargement des notifications',
      child: ListView(
        key: const Key('notifications-chargement'),
        physics: const NeverScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
        children: [
          CarteListe(children: [
            for (var i = 0; i < 5; i++)
              Padding(
                padding: const EdgeInsets.all(16),
                child: Row(children: [
                  Container(
                    width: 40,
                    height: 40,
                    decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(12)),
                  ),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      barre(0.45, 12),
                      const SizedBox(height: 10),
                      barre(0.9, 10),
                    ]),
                  ),
                ]),
              ),
          ]),
        ],
      ),
    );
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
      padding: const EdgeInsets.fromLTRB(16, 0, 8, 0),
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
