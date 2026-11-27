import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/fidelite.dart';
import '../../domain/entities/promotion.dart';
import '../providers/fidelite_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Espace fidélité du chauffeur (section 10) : niveau et progression, points, défis en cours, parrainage.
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
          donnees: (f) => ListView(padding: const EdgeInsets.all(16), children: [
            _CarteNiveau(fidelite: f),
            const SizedBox(height: 12),
            _CartePoints(fidelite: f),
            const SizedBox(height: 16),
            Text('Défis en cours', style: Theme.of(context).textTheme.titleMedium),
            if (f.promotions.isEmpty)
              const Padding(padding: EdgeInsets.all(8), child: Text('Aucun défi pour le moment')),
            for (final p in f.promotions) _CarteDefi(promotion: p),
            const SizedBox(height: 16),
            _CarteParrainage(fidelite: f),
            const SizedBox(height: 16),
            Text('Mes primes', style: Theme.of(context).textTheme.titleMedium),
            if (f.recompenses.isEmpty) const Padding(padding: EdgeInsets.all(8), child: Text('Aucune prime')),
            for (final r in f.recompenses)
              ListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(r.libelle),
                subtitle: Text(date(r.creeLe)),
                trailing: Column(mainAxisAlignment: MainAxisAlignment.center, crossAxisAlignment: CrossAxisAlignment.end,
                    children: [
                      Text(r.montant > 0 ? fcfa(r.montant) : '${r.points} pts'),
                      Text(r.statut.libelle, style: Theme.of(context).textTheme.bodySmall),
                    ]),
              ),
          ]),
        ),
      ),
    );
  }
}

class _CarteNiveau extends StatelessWidget {
  const _CarteNiveau({required this.fidelite});

  final Fidelite fidelite;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            const Icon(Icons.workspace_premium),
            const SizedBox(width: 8),
            Text('Niveau ${niveau(fidelite.niveau)}',
                key: const Key('niveau-actuel'), style: theme.textTheme.titleLarge),
          ]),
          const SizedBox(height: 12),
          LinearProgressIndicator(value: fidelite.progressionNiveau),
          const SizedBox(height: 6),
          Text(fidelite.niveauSuivant == null
              ? '${fidelite.coursesDuMois} courses ce mois : vous êtes au plus haut niveau.'
              : '${fidelite.coursesDuMois} / ${fidelite.seuilNiveauSuivant} courses ce mois pour passer '
                  '${niveau(fidelite.niveauSuivant!)} le mois prochain.'),
          Text('Un retard de remboursement fait descendre d\'un niveau.', style: theme.textTheme.bodySmall),
        ]),
      ),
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
        title: const Text('Échanger des points'),
        content: Text('${fidelite.pointsParEchange} points contre ${fcfa(fidelite.valeurEchange)} '
            'crédités sur votre solde Yango ?'),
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
  Widget build(BuildContext context, WidgetRef ref) => Card(
        child: ListTile(
          leading: const Icon(Icons.stars_outlined),
          title: Text('${fidelite.points} points', key: const Key('solde-points')),
          subtitle: Text('${fidelite.pointsParEchange} points = ${fcfa(fidelite.valeurEchange)}'),
          trailing: FilledButton(
            key: const Key('bouton-echanger'),
            onPressed: fidelite.lotsDisponibles == 0 ? null : () => _echanger(context, ref),
            child: const Text('Échanger'),
          ),
        ),
      );
}

class _CarteDefi extends StatelessWidget {
  const _CarteDefi({required this.promotion});

  final PromotionEnCours promotion;

  @override
  Widget build(BuildContext context) {
    final gain = promotion.typeGain == 'POINTS'
        ? '${promotion.recompense} points'
        : promotion.typeGain == 'POURCENTAGE'
            ? '${promotion.recompense} %'
            : fcfa(promotion.recompense);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Expanded(child: Text(promotion.libelle, style: Theme.of(context).textTheme.titleSmall)),
            Text(gain, style: const TextStyle(fontWeight: FontWeight.bold)),
          ]),
          Text(libelleRecurrence(promotion.recurrence), style: Theme.of(context).textTheme.bodySmall),
          const SizedBox(height: 8),
          LinearProgressIndicator(
              value: promotion.objectif == 0 ? 1 : (promotion.progression / promotion.objectif).clamp(0, 1).toDouble()),
          const SizedBox(height: 4),
          Text(promotion.atteint
              ? 'Objectif atteint, la prime sera calculée à la fin de la période'
              : '${promotion.progression} / ${promotion.objectif} · ${libelleMetrique(promotion.metrique)}'),
        ]),
      ),
    );
  }
}

class _CarteParrainage extends StatelessWidget {
  const _CarteParrainage({required this.fidelite});

  final Fidelite fidelite;

  @override
  Widget build(BuildContext context) => Card(
        child: ListTile(
          leading: const Icon(Icons.group_add_outlined),
          title: Text('Mon code de parrainage : ${fidelite.codeParrainage}', key: const Key('code-parrainage')),
          subtitle: Text('${fidelite.filleuls} filleul(s). Donnez ce code à un chauffeur qui rejoint le parc.'),
          trailing: IconButton(
            tooltip: 'Copier',
            icon: const Icon(Icons.copy),
            onPressed: () async {
              final messager = ScaffoldMessenger.of(context);
              await Clipboard.setData(ClipboardData(text: fidelite.codeParrainage));
              messager.showSnackBar(const SnackBar(content: Text('Code copié')));
            },
          ),
        ),
      );
}
