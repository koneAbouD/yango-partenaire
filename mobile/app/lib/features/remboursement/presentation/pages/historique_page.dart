import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../avance/presentation/widgets/pastille_statut.dart';
import '../providers/remboursement_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Historique du chauffeur : avances, remboursements et retenues.
class HistoriquePage extends ConsumerWidget {
  const HistoriquePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final historique = ref.watch(monHistoriqueProvider);
    return DefaultTabController(
      length: 2,
      child: Scaffold(
        appBar: const AppHeader(
          title: 'Historique',
          bottom: TabBar(tabs: [Tab(text: 'Avances'), Tab(text: 'Remboursements')]),
        ),
        body: Asynchrone(
          valeur: historique,
          reessayer: () => ref.invalidate(monHistoriqueProvider),
          donnees: (h) => TabBarView(children: [
            h.avances.isEmpty
                ? const Center(child: Text('Aucune avance'))
                : ListView.separated(
                    itemCount: h.avances.length,
                    separatorBuilder: (_, _) => const Divider(height: 1),
                    itemBuilder: (context, i) {
                      final a = h.avances[i];
                      return ListTile(
                        title: Text(fcfa(a.montant)),
                        subtitle: Text('Demandée le ${date(a.demandeeLe)}'
                            '${a.statut.ouverte ? ' · reste ${fcfa(a.resteDu)}' : ''}'),
                        trailing: PastilleStatut(a.statut),
                        onTap: () => context.push('/chauffeur/avances/${a.id}'),
                      );
                    },
                  ),
            h.remboursements.isEmpty
                ? const Center(child: Text('Aucun remboursement'))
                : ListView.separated(
                    itemCount: h.remboursements.length,
                    separatorBuilder: (_, _) => const Divider(height: 1),
                    itemBuilder: (context, i) {
                      final r = h.remboursements[i];
                      return ListTile(
                        leading: Icon(r.canal == 'RETENUE_YANGO' ? Icons.autorenew : Icons.payments_outlined),
                        title: Text(fcfa(r.montant)),
                        subtitle: Text('${r.libelleCanal} · ${dateHeure(r.date)}'),
                      );
                    },
                  ),
          ]),
        ),
      ),
    );
  }
}
