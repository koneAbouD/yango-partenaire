import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../avance/domain/entities/statut_avance.dart';
import '../../../avance/presentation/providers/avance_providers.dart';
import '../../../avance/presentation/widgets/pastille_statut.dart';
import '../../../remboursement/presentation/providers/remboursement_providers.dart';
import '../../../remboursement/presentation/widgets/encaissement_especes_dialog.dart';
import '../providers/recouvrement_providers.dart';

class RecouvrementPage extends ConsumerWidget {
  const RecouvrementPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final dettes = ref.watch(dettesEnRetardProvider);
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    return RefreshIndicator(
      onRefresh: () => ref.refresh(dettesEnRetardProvider.future),
      child: Asynchrone(
        valeur: dettes,
        reessayer: () => ref.invalidate(dettesEnRetardProvider),
        donnees: (liste) => liste.isEmpty
            ? ListView(children: const [SizedBox(height: 120), Center(child: Text('Aucune dette en retard'))])
            : ListView.separated(
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) {
                  final d = liste[i];
                  return ListTile(
                    leading: CircleAvatar(
                      backgroundColor: d.joursRetard > 15 ? Colors.red.shade100 : Colors.orange.shade100,
                      child: Text('${d.joursRetard}j'),
                    ),
                    title: Text('${d.nom} · ${fcfa(d.restant)}'),
                    subtitle: Text('${d.telephone ?? ''} · échéance du ${date(d.plusAncienneEcheance)}'
                        '${d.contentieuxPropose && d.statut != StatutAvance.contentieux ? ' · contentieux proposé' : ''}'),
                    onTap: () => context.go('/gestion/chauffeurs/${d.chauffeurId}'),
                    trailing: Wrap(spacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
                      PastilleStatut(d.statut),
                      if (admin && d.statut != StatutAvance.contentieux)
                        IconButton(
                          tooltip: 'Passer en contentieux',
                          icon: const Icon(Icons.gavel),
                          onPressed: () async {
                            final motif = await demanderTexte(context, titre: 'Contentieux', libelle: 'Motif');
                            if (motif == null || !context.mounted) return;
                            if (await executer(context,
                                () => ref.read(avanceRepositoryProvider).passerEnContentieux(d.avanceId, motif).ouEchec(),
                                succes: 'Dette passée en contentieux')) {
                              ref.invalidate(dettesEnRetardProvider);
                            }
                          },
                        ),
                      FilledButton.tonal(
                        onPressed: () async {
                          if (await encaisserEspeces(
                              context, ref.read(remboursementRepositoryProvider), d.chauffeurId, d.restant)) {
                            ref.invalidate(dettesEnRetardProvider);
                          }
                        },
                        child: const Text('Encaisser'),
                      ),
                    ]),
                  );
                },
              ),
      ),
    );
  }
}
