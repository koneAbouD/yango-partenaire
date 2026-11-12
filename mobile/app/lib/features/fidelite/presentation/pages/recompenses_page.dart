import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/fidelite.dart';
import '../providers/fidelite_providers.dart';
import '../widgets/pastille_recompense.dart';

/// Récompenses du parc ; celles qui dépassent le seuil de versement automatique attendent une validation.
class RecompensesPage extends ConsumerStatefulWidget {
  const RecompensesPage({super.key});

  @override
  ConsumerState<RecompensesPage> createState() => _RecompensesPageState();
}

class _RecompensesPageState extends ConsumerState<RecompensesPage> {
  StatutRecompense? _statut = StatutRecompense.enAttente;

  Future<void> _decider(Recompense r, bool accepter) async {
    String? motif;
    if (!accepter) {
      motif = await demanderTexte(context, titre: 'Refuser la prime', libelle: 'Motif');
      if (motif == null) return;
    }
    if (!mounted) return;
    final ok = await executer(context,
        () => ref.read(fideliteRepositoryProvider).deciderRecompense(r.id, accepter: accepter, motif: motif).ouEchec(),
        succes: accepter ? 'Prime validée : versement Yango planifié' : 'Prime refusée, budget rendu');
    if (ok) ref.invalidate(recompensesProvider);
  }

  @override
  Widget build(BuildContext context) {
    final liste = ref.watch(recompensesProvider(_statut));
    return Column(children: [
      Padding(
        padding: const EdgeInsets.all(12),
        child: Wrap(spacing: 8, children: [
          ChoiceChip(label: const Text('Toutes'), selected: _statut == null, onSelected: (_) => setState(() => _statut = null)),
          for (final s in StatutRecompense.values)
            ChoiceChip(label: Text(s.libelle), selected: _statut == s, onSelected: (_) => setState(() => _statut = s)),
        ]),
      ),
      Expanded(
        child: Asynchrone(
          valeur: liste,
          reessayer: () => ref.invalidate(recompensesProvider(_statut)),
          donnees: (recompenses) => recompenses.isEmpty
              ? const Center(child: Text('Aucune récompense'))
              : ListView.separated(
                  itemCount: recompenses.length,
                  separatorBuilder: (_, _) => const Divider(height: 1),
                  itemBuilder: (_, i) {
                    final r = recompenses[i];
                    return ListTile(
                      key: Key('recompense-${r.id}'),
                      title: Text(r.libelle),
                      subtitle: Text('${r.type} · ${r.periode} · ${date(r.creeLe)}'
                          '${r.motif == null ? '' : '\n${r.motif}'}'),
                      isThreeLine: r.motif != null,
                      trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                        Text(r.montant > 0 ? fcfa(r.montant) : '${r.points} pts'),
                        const SizedBox(width: 8),
                        if (r.statut == StatutRecompense.enAttente) ...[
                          IconButton(
                              key: Key('valider-${r.id}'),
                              tooltip: 'Valider',
                              icon: const Icon(Icons.check_circle_outline, color: Colors.green),
                              onPressed: () => _decider(r, true)),
                          IconButton(
                              tooltip: 'Refuser',
                              icon: const Icon(Icons.cancel_outlined, color: Colors.red),
                              onPressed: () => _decider(r, false)),
                        ] else
                          PastilleRecompense(r.statut),
                      ]),
                    );
                  },
                ),
        ),
      ),
    ]);
  }
}
