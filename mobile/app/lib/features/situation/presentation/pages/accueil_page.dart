import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/tuile_raccourci.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../changement_numero/presentation/providers/changement_numero_providers.dart';
import '../../../changement_numero/presentation/widgets/carte_numero.dart';
import '../../../vehicule/presentation/providers/vehicule_providers.dart';
import '../../../vehicule/presentation/widgets/carte_vehicule.dart';
import '../../domain/entities/situation_chauffeur.dart';
import '../providers/situation_providers.dart';

/// Accueil chauffeur (section 10), en « tableau de bord » : le solde Yango et la recharge en vedette, puis la
/// dette et la prochaine échéance, puis les raccourcis (véhicule, numéro, historique, et « Plus » pour les services à venir). Couleurs tirées
/// du thème (graine jaune Yango), dans la matière des pages Réglages et connexion.
class AccueilChauffeurPage extends ConsumerWidget {
  const AccueilChauffeurPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final situation = ref.watch(maSituationProvider);
    final niveauActuel = situation.valueOrNull?.niveau;
    return Scaffold(
      appBar: AppHeader(
        title: '',
        showBack: false,
        leading: AppHeaderAction(
          key: const Key('entete-menu'),
          icon: Icons.menu_rounded,
          tooltip: 'Menu',
          onTap: () => context.push('/reglages'),
        ),
        actions: [if (niveauActuel != null) _PastilleNiveau(niveau(niveauActuel))],
      ),
      body: RefreshIndicator(
        onRefresh: () {
          ref.invalidate(monVehiculeProvider);
          ref.invalidate(maDemandeNumeroProvider);
          return ref.refresh(maSituationProvider.future);
        },
        child: Asynchrone(
          valeur: situation,
          reessayer: () => ref.invalidate(maSituationProvider),
          donnees: (s) => ListView(padding: const EdgeInsets.fromLTRB(16, 4, 16, 24), children: [
            _Salutation(situation: s),
            const SizedBox(height: 18),
            if (s.bloque) ...[
              _CarteBlocage(motifs: s.motifsBlocage),
              const SizedBox(height: 12),
            ],
            _CarteSolde(situation: s),
            const SizedBox(height: 12),
            _CarteDette(situation: s),
            const SizedBox(height: 12),
            const _GrilleRaccourcis(),
          ]),
        ),
      ),
    );
  }
}

/// Niveau de fidélité dans l'en-tête, comme sur la maquette : pastille blanche à fin contour, médaille et libellé
/// brun doré. Purement informative (pas d'action) : la fidélité s'ouvre depuis les raccourcis.
class _PastilleNiveau extends StatelessWidget {
  const _PastilleNiveau(this.libelle);

  final String libelle;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Semantics(
      label: 'Niveau $libelle',
      excludeSemantics: true,
      child: Container(
        key: const Key('entete-niveau'),
        height: AppHeaderAction.hauteur,
        padding: const EdgeInsets.symmetric(horizontal: 14),
        decoration: BoxDecoration(
          color: scheme.surfaceContainerLowest,
          borderRadius: BorderRadius.circular(AppHeaderAction.hauteur / 2),
          border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.6)),
        ),
        child: Row(mainAxisSize: MainAxisSize.min, children: [
          Icon(Icons.workspace_premium_outlined, size: 18, color: scheme.onPrimaryContainer),
          const SizedBox(width: 6),
          Text(
            libelle,
            style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w600, color: scheme.onPrimaryContainer),
          ),
        ]),
      ),
    );
  }
}

class _Salutation extends ConsumerWidget {
  const _Salutation({required this.situation});

  final SituationChauffeur situation;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final salutation = ref.watch(sessionProvider).valueOrNull?.salutation;
    final theme = Theme.of(context);
    return Text(
      'Bonjour ${salutation ?? situation.nom}',
      style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.5),
    );
  }
}

/// Carte vedette, jaune Yango : solde Yango et bouton de recharge. Le crédit disponible est montré à la recharge.
class _CarteSolde extends StatelessWidget {
  const _CarteSolde({required this.situation});

  final SituationChauffeur situation;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final encre = scheme.onPrimaryContainer;
    final rechargePossible = !situation.bloque && situation.creditDisponible > 0;
    return Container(
      padding: const EdgeInsets.fromLTRB(18, 18, 18, 16),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(24),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [scheme.primaryContainer, Color.lerp(scheme.primaryContainer, scheme.surfaceContainerLowest, 0.45)!],
        ),
        border: Border.all(color: scheme.primary.withValues(alpha: 0.12)),
        boxShadow: [
          BoxShadow(color: scheme.primary.withValues(alpha: 0.08), blurRadius: 20, offset: const Offset(0, 6)),
        ],
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text('Solde Yango', style: theme.textTheme.labelLarge?.copyWith(color: encre)),
        const SizedBox(height: 2),
        Text(
          // Pas encore reçu de Yango : ne pas laisser croire à un solde nul.
          situation.soldeYango == null ? '—' : fcfa(situation.soldeYango!),
          key: const Key('solde-yango'),
          style: theme.textTheme.headlineLarge?.copyWith(
            fontWeight: FontWeight.w800,
            letterSpacing: -1,
            color: encre,
          ),
        ),
        if (situation.enAttente > 0) ...[
          const SizedBox(height: 8),
          Text(
            'Recharge en cours : ${fcfa(situation.enAttente)}',
            style: theme.textTheme.bodySmall?.copyWith(color: encre.withValues(alpha: 0.85)),
          ),
        ],
        const SizedBox(height: 16),
        FilledButton.icon(
          key: const Key('bouton-recharge'),
          onPressed: rechargePossible ? () => context.push('/chauffeur/recharge') : null,
          icon: const Icon(Icons.bolt_rounded),
          label: const Text('Demander une recharge'),
          style: FilledButton.styleFrom(
            minimumSize: const Size.fromHeight(52),
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
            textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
          ),
        ),
      ]),
    );
  }
}

/// Dette en cours et prochaine échéance (rouge si en retard).
class _CarteDette extends StatelessWidget {
  const _CarteDette({required this.situation});

  final SituationChauffeur situation;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final echeance = situation.prochaineEcheance;
    final enRetard = echeance != null && echeance.isBefore(DateTime.now());
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.45)),
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          Text('Dette en cours', style: theme.textTheme.titleSmall?.copyWith(color: scheme.onSurfaceVariant)),
          const Spacer(),
          Text(
            fcfa(situation.encours),
            style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800, color: scheme.onSurface),
          ),
        ]),
        if (echeance != null) ...[
          const SizedBox(height: 12),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
            decoration: BoxDecoration(
              color: enRetard ? scheme.errorContainer : scheme.surfaceContainerLow,
              borderRadius: BorderRadius.circular(12),
            ),
            child: Row(children: [
              Icon(
                enRetard ? Icons.warning_amber_rounded : Icons.event_outlined,
                size: 18,
                color: enRetard ? scheme.onErrorContainer : scheme.onSurfaceVariant,
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  enRetard
                      ? 'En retard depuis le ${dateHeure(echeance)} : ${fcfa(situation.montantProchaineEcheance)}'
                      : 'Prochaine échéance : ${fcfa(situation.montantProchaineEcheance)} avant le ${dateHeure(echeance)}',
                  style: theme.textTheme.bodySmall?.copyWith(
                    fontWeight: FontWeight.w600,
                    color: enRetard ? scheme.onErrorContainer : scheme.onSurface,
                  ),
                ),
              ),
            ]),
          ),
        ],
      ]),
    );
  }
}

class _CarteBlocage extends StatelessWidget {
  const _CarteBlocage({required this.motifs});

  final List<String> motifs;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(16)),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(Icons.lock_outline_rounded, size: 20, color: scheme.onErrorContainer),
        const SizedBox(width: 10),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(
              'Nouvelles recharges bloquées',
              style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700, color: scheme.onErrorContainer),
            ),
            const SizedBox(height: 2),
            Text(motifs.join('\n'), style: theme.textTheme.bodySmall?.copyWith(color: scheme.onErrorContainer)),
          ]),
        ),
      ]),
    );
  }
}

class _TitreSection extends StatelessWidget {
  const _TitreSection(this.texte);

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 0, 4, 10),
      child: Text(
        texte,
        style: theme.textTheme.titleSmall?.copyWith(
          fontWeight: FontWeight.w700,
          color: theme.colorScheme.onSurfaceVariant,
        ),
      ),
    );
  }
}

/// Raccourcis en grille 2 × 2 : cibles larges, lisibles d'un coup d'œil.
class _GrilleRaccourcis extends StatelessWidget {
  const _GrilleRaccourcis();

  @override
  Widget build(BuildContext context) {
    final tuiles = [
      const CarteVehicule(),
      const CarteNumero(),
      TuileRaccourci(
        key: const Key('bouton-historique'),
        icone: Icons.history_rounded,
        titre: 'Historique',
        sousTitre: 'Avances et paiements',
        onTap: () => context.push('/chauffeur/historique'),
      ),
      TuileRaccourci(
        key: const Key('bouton-plus'),
        icone: Icons.more_horiz_rounded,
        titre: 'Plus',
        sousTitre: 'Autres services',
        onTap: () => _ouvrirPlus(context),
      ),
    ];
    return Column(children: [
      for (var i = 0; i < tuiles.length; i += 2) ...[
        if (i > 0) const SizedBox(height: 10),
        IntrinsicHeight(
          child: Row(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Expanded(child: tuiles[i]),
            const SizedBox(width: 10),
            Expanded(child: tuiles[i + 1]),
          ]),
        ),
      ],
    ]);
  }
}

/// Réparation de Yango Pro (ADR 0038), et services pas encore ouverts aux chauffeurs ; à l'ouverture, rétablir aussi
/// les liens des notifications.
Future<void> _ouvrirPlus(BuildContext context) => showModalBottomSheet<void>(
      context: context,
      showDragHandle: true,
      builder: (feuille) => SafeArea(
        child: SingleChildScrollView(
          key: const Key('feuille-plus'),
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 20),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            const _TitreSection('Autres services'),
            CarteListe(children: [
              LignePremium(
                key: const Key('bouton-reparer-yango'),
                icone: Icons.build_outlined,
                titre: 'Réparer Yango Pro',
                sousTitre: 'Si l\'application ne fonctionne plus correctement',
                trailing: const Icon(Icons.chevron_right_rounded),
                onTap: () {
                  Navigator.pop(feuille);
                  context.push('/chauffeur/reparer-yango');
                },
              ),
            ]),
            const SizedBox(height: 10),
            const IntrinsicHeight(
              child: Row(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                Expanded(
                  child: TuileRaccourci(
                    key: Key('bouton-fidelite'),
                    icone: Icons.workspace_premium_outlined,
                    titre: 'Fidélité',
                    sousTitre: 'Points et primes',
                    attenue: true,
                    badge: PastilleStatutPremium(texte: 'Bientôt', couleur: Colors.orange),
                  ),
                ),
                SizedBox(width: 10),
                Expanded(
                  child: TuileRaccourci(
                    key: Key('bouton-rembourser'),
                    icone: Icons.payments_outlined,
                    titre: 'Rembourser',
                    sousTitre: 'Payer une échéance',
                    attenue: true,
                    badge: PastilleStatutPremium(texte: 'Bientôt', couleur: Colors.orange),
                  ),
                ),
              ]),
            ),
          ]),
        ),
      ),
    );
