import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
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
    final scheme = Theme.of(context).colorScheme;
    return Column(children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(28, 0, 28, 8),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: largeurMaxGestion),
            child: Align(
              alignment: Alignment.centerLeft,
              child: FiltresGestion<StatutRecompense?>(
                options: [
                  for (final s in StatutRecompense.values) (s, s.libelle),
                  (null, 'Toutes'),
                ],
                selection: _statut,
                onChanged: (s) => setState(() => _statut = s),
              ),
            ),
          ),
        ),
      ),
      Expanded(
        child: Asynchrone(
          valeur: liste,
          reessayer: () => ref.invalidate(recompensesProvider(_statut)),
          donnees: (recompenses) => ContenuGestion(
            onRefresh: () => ref.refresh(recompensesProvider(_statut).future),
            children: [
              ListeGestion(
                titre: _statut == null ? 'Toutes les récompenses' : _statut!.libelle,
                sousTitre: _statut == StatutRecompense.enAttente && recompenses.isNotEmpty
                    ? 'Au-delà du seuil de versement automatique : validez avant le versement chez Yango'
                    : null,
                vide: 'Aucune récompense',
                lignes: [
                  for (final r in recompenses)
                    LigneGestion(
                      key: Key('recompense-${r.id}'),
                      avatar: AvatarInitiales('', icone: r.montant > 0 ? Icons.redeem_outlined : Icons.stars_rounded),
                      titre: r.libelle,
                      badge: r.statut == StatutRecompense.enAttente ? null : PastilleRecompense(r.statut),
                      sousTitre: '${r.type} · ${r.periode} · ${date(r.creeLe)}${r.motif == null ? '' : '\n${r.motif}'}',
                      trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                        Text(r.montant > 0 ? fcfa(r.montant) : '${r.points} pts',
                            style: const TextStyle(fontWeight: FontWeight.w800)),
                        if (r.statut == StatutRecompense.enAttente) ...[
                          const SizedBox(width: 12),
                          IconButton.filledTonal(
                              key: Key('valider-${r.id}'),
                              tooltip: 'Valider',
                              icon: const Icon(Icons.check_rounded, color: Colors.green),
                              onPressed: () => _decider(r, true)),
                          const SizedBox(width: 6),
                          IconButton.outlined(
                              tooltip: 'Refuser',
                              icon: Icon(Icons.close_rounded, color: scheme.error),
                              onPressed: () => _decider(r, false)),
                        ],
                      ]),
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
    ]);
  }
}
