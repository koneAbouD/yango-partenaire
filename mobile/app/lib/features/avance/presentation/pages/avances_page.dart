import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/avance.dart';
import '../providers/avance_providers.dart';
import '../widgets/pastille_statut.dart';

/// File de validation, recharges en cours et recharges en échec (back-office).
class AvancesPage extends StatelessWidget {
  const AvancesPage({super.key});

  @override
  Widget build(BuildContext context) => const DefaultTabController(
        length: 3,
        child: Column(children: [
          TabBar(tabs: [Tab(text: 'À valider'), Tab(text: 'Recharges en cours'), Tab(text: 'En échec')]),
          Expanded(
            child: TabBarView(children: [
              _ListeAvances(statut: 'DEMANDEE', actions: true),
              _ListeAvances(statut: 'RECHARGE_EN_COURS'),
              _ListeAvances(statut: 'ECHEC_RECHARGE'),
            ]),
          ),
        ]),
      );
}

class _ListeAvances extends ConsumerWidget {
  const _ListeAvances({required this.statut, this.actions = false});

  final String statut;
  final bool actions;

  Future<void> _valider(BuildContext context, WidgetRef ref, Avance a) async {
    final ok = await executer(context, () => ref.read(avanceRepositoryProvider).valider(a.id).ouEchec(),
        succes: 'Avance validée');
    if (ok) ref.invalidate(avancesParStatutProvider);
  }

  Future<void> _refuser(BuildContext context, WidgetRef ref, Avance a) async {
    final motif = await demanderTexte(context, titre: 'Refuser l\'avance', libelle: 'Motif du refus');
    if (motif == null || !context.mounted) return;
    final ok = await executer(context, () => ref.read(avanceRepositoryProvider).refuser(a.id, motif).ouEchec(),
        succes: 'Avance refusée');
    if (ok) ref.invalidate(avancesParStatutProvider);
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final avances = ref.watch(avancesParStatutProvider(statut));
    return RefreshIndicator(
      onRefresh: () => ref.refresh(avancesParStatutProvider(statut).future),
      child: Asynchrone(
        valeur: avances,
        reessayer: () => ref.invalidate(avancesParStatutProvider(statut)),
        donnees: (liste) => liste.isEmpty
            ? ListView(children: const [SizedBox(height: 120), Center(child: Text('Rien à afficher'))])
            : ListView.separated(
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) {
                  final a = liste[i];
                  final details = [
                    'Niveau ${niveau(a.niveau)}',
                    'demandée le ${dateHeure(a.demandeeLe)}',
                    if (a.demandeePar != null) 'par ${a.demandeePar}',
                    if (a.premiereValidationPar != null) '1re validation : ${a.premiereValidationPar}',
                    if (a.motifEchec != null) a.motifEchec!,
                  ].join(' · ');
                  return ListTile(
                    title: Text(fcfa(a.montant)),
                    subtitle: Text(details),
                    onTap: () => context.go('/gestion/chauffeurs/${a.chauffeurId}'),
                    trailing: actions
                        ? Wrap(spacing: 8, children: [
                            OutlinedButton(onPressed: () => _refuser(context, ref, a), child: const Text('Refuser')),
                            FilledButton(onPressed: () => _valider(context, ref, a), child: const Text('Valider')),
                          ])
                        : PastilleStatut(a.statut),
                  );
                },
              ),
      ),
    );
  }
}
