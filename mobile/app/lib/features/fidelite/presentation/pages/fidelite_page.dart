import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/fidelite.dart';
import '../../domain/entities/promotion.dart';
import '../providers/fidelite_providers.dart';

/// Espace fidélité du chauffeur (section 10) : niveau et progression en vedette, points et échange, défis en
/// cours, parrainage, primes. Couleurs tirées du thème (graine jaune Yango).
class FidelitePage extends ConsumerWidget {
  const FidelitePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final fidelite = ref.watch(maFideliteProvider);
    return Scaffold(
      appBar: const AppHeader(title: 'Ma fidélité'),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(maFideliteProvider.future),
        child: Asynchrone(
          valeur: fidelite,
          reessayer: () => ref.invalidate(maFideliteProvider),
          donnees: (f) => ListView(padding: const EdgeInsets.fromLTRB(16, 4, 16, 24), children: [
            _CarteNiveau(fidelite: f),
            const SizedBox(height: 12),
            _CartePoints(fidelite: f),
            const SizedBox(height: 22),
            const TitreSection('Défis en cours'),
            if (f.promotions.isEmpty)
              const EtatVide(icone: Icons.flag_outlined, texte: 'Aucun défi pour le moment')
            else
              for (final p in f.promotions) ...[_CarteDefi(promotion: p), const SizedBox(height: 10)],
            const SizedBox(height: 12),
            const TitreSection('Parrainage'),
            _CarteParrainage(fidelite: f),
            const SizedBox(height: 22),
            const TitreSection('Mes primes'),
            if (f.recompenses.isEmpty)
              const EtatVide(icone: Icons.redeem_outlined, texte: 'Aucune prime pour le moment')
            else
              CarteListe(children: [
                for (final r in f.recompenses)
                  LignePremium(
                    icone: r.montant > 0 ? Icons.payments_outlined : Icons.stars_outlined,
                    titre: r.libelle,
                    sousTitre: '${date(r.creeLe)} · ${r.statut.libelle}',
                    sousTitreLignes: 1,
                    trailing: Text(
                      r.montant > 0 ? fcfa(r.montant) : '${r.points} pts',
                      style: Theme.of(context).textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800),
                    ),
                  ),
              ]),
          ]),
        ),
      ),
    );
  }
}

/// Niveau du mois en vedette : médaille, progression vers le niveau suivant.
class _CarteNiveau extends StatelessWidget {
  const _CarteNiveau({required this.fidelite});

  final Fidelite fidelite;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final encre = scheme.onPrimaryContainer;
    return CarteVedette(
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          Container(
            width: 52,
            height: 52,
            decoration: BoxDecoration(
              color: scheme.surfaceContainerLowest,
              shape: BoxShape.circle,
              border: Border.all(color: scheme.primary.withValues(alpha: 0.25)),
            ),
            child: Icon(Icons.workspace_premium_rounded, size: 28, color: scheme.primary),
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('Mon niveau', style: theme.textTheme.labelLarge?.copyWith(color: encre)),
              Text(
                'Niveau ${niveau(fidelite.niveau)}',
                key: const Key('niveau-actuel'),
                style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, color: encre),
              ),
            ]),
          ),
        ]),
        const SizedBox(height: 16),
        JaugePremium(valeur: fidelite.progressionNiveau, surVedette: true),
        const SizedBox(height: 8),
        Text(
          fidelite.niveauSuivant == null
              ? '${fidelite.coursesDuMois} courses ce mois : vous êtes au plus haut niveau.'
              : '${fidelite.coursesDuMois} / ${fidelite.seuilNiveauSuivant} courses ce mois pour passer '
                  '${niveau(fidelite.niveauSuivant!)} le mois prochain.',
          style: theme.textTheme.bodyMedium?.copyWith(color: encre, fontWeight: FontWeight.w600),
        ),
        const SizedBox(height: 4),
        Text('Un retard de remboursement fait descendre d\'un niveau.',
            style: theme.textTheme.bodySmall?.copyWith(color: encre.withValues(alpha: 0.8))),
      ]),
    );
  }
}

class _CartePoints extends ConsumerWidget {
  const _CartePoints({required this.fidelite});

  final Fidelite fidelite;

  Future<void> _echanger(BuildContext context, WidgetRef ref) async {
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.stars_rounded),
        title: const Text('Échanger des points'),
        content: Text(
          '${fidelite.pointsParEchange} points contre ${fcfa(fidelite.valeurEchange)} crédités sur votre solde Yango ?',
          textAlign: TextAlign.center,
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Échanger')),
        ],
      ),
    );
    if (confirme != true || !context.mounted) return;
    final ok = await executer(context, () => ref.read(fideliteRepositoryProvider).echangerPoints(1).ouEchec(),
        succes: 'Échange enregistré : le crédit arrive sur votre solde Yango.');
    if (ok) ref.invalidate(maFideliteProvider);
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return CartePremium(
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          const PastilleIcone(Icons.stars_rounded, taille: 48),
          const SizedBox(width: 14),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(
                '${fidelite.points} points',
                key: const Key('solde-points'),
                style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800),
              ),
              Text(
                '${fidelite.pointsParEchange} points = ${fcfa(fidelite.valeurEchange)} sur votre solde Yango',
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant),
              ),
            ]),
          ),
        ]),
        const SizedBox(height: 14),
        FilledButton(
          key: const Key('bouton-echanger'),
          onPressed: fidelite.lotsDisponibles == 0 ? null : () => _echanger(context, ref),
          style: styleBoutonPrincipal(hauteur: 48),
          child: contenuBouton(context, 'Échanger', icone: Icons.swap_horiz_rounded),
        ),
      ]),
    );
  }
}

class _CarteDefi extends StatelessWidget {
  const _CarteDefi({required this.promotion});

  final PromotionEnCours promotion;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final gain = promotion.typeGain == 'POINTS'
        ? '${promotion.recompense} points'
        : promotion.typeGain == 'POURCENTAGE'
            ? '${promotion.recompense} %'
            : fcfa(promotion.recompense);
    final valeur = promotion.objectif == 0 ? 1.0 : promotion.progression / promotion.objectif;
    return CartePremium(
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          PastilleIcone(promotion.atteint ? Icons.emoji_events_outlined : Icons.flag_outlined),
          const SizedBox(width: 12),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(promotion.libelle, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
              Text(libelleRecurrence(promotion.recurrence),
                  style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
            ]),
          ),
          const SizedBox(width: 8),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
            decoration: BoxDecoration(color: scheme.primaryContainer, borderRadius: BorderRadius.circular(20)),
            child: Text(gain,
                style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
          ),
        ]),
        const SizedBox(height: 14),
        JaugePremium(valeur: valeur, hauteur: 6, atteinte: promotion.atteint),
        const SizedBox(height: 8),
        Text(
          promotion.atteint
              ? 'Objectif atteint, la prime sera calculée à la fin de la période'
              : '${promotion.progression} / ${promotion.objectif} · ${libelleMetrique(promotion.metrique)}',
          style: theme.textTheme.bodySmall?.copyWith(fontWeight: FontWeight.w600),
        ),
      ]),
    );
  }
}

/// Code de parrainage dans un encadré pointillé jaune pâle, copiable d'un geste.
class _CarteParrainage extends StatelessWidget {
  const _CarteParrainage({required this.fidelite});

  final Fidelite fidelite;

  Future<void> _copier(BuildContext context) async {
    final messager = ScaffoldMessenger.of(context);
    await Clipboard.setData(ClipboardData(text: fidelite.codeParrainage));
    messager.showSnackBar(const SnackBar(content: Text('Code copié')));
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return CartePremium(
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Text(
          'Donnez ce code à un chauffeur qui rejoint le parc.',
          style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant),
        ),
        const SizedBox(height: 12),
        Material(
          color: scheme.primaryContainer.withValues(alpha: 0.55),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
            side: BorderSide(color: scheme.primary.withValues(alpha: 0.3)),
          ),
          clipBehavior: Clip.antiAlias,
          child: InkWell(
            onTap: () => _copier(context),
            child: Padding(
              padding: const EdgeInsets.fromLTRB(16, 12, 8, 12),
              child: Row(children: [
                Expanded(
                  child: Text(
                    fidelite.codeParrainage,
                    key: const Key('code-parrainage'),
                    style: theme.textTheme.titleLarge?.copyWith(
                      fontWeight: FontWeight.w800,
                      letterSpacing: 2,
                      color: scheme.onPrimaryContainer,
                    ),
                  ),
                ),
                IconButton(
                  tooltip: 'Copier',
                  icon: Icon(Icons.copy_rounded, color: scheme.onPrimaryContainer),
                  onPressed: () => _copier(context),
                ),
              ]),
            ),
          ),
        ),
        const SizedBox(height: 10),
        Row(children: [
          Icon(Icons.group_outlined, size: 18, color: scheme.onSurfaceVariant),
          const SizedBox(width: 6),
          Text('${fidelite.filleuls} filleul(s)', style: theme.textTheme.bodySmall?.copyWith(fontWeight: FontWeight.w600)),
        ]),
      ]),
    );
  }
}
