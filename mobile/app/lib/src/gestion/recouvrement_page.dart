import 'package:api_client/api_client.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../commun/format.dart';
import '../commun/widgets.dart';
import '../providers.dart';
import 'donnees_gestion.dart';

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
                                () => ref.read(apiProvider).passerEnContentieux(d.avanceId, motif),
                                succes: 'Dette passée en contentieux')) {
                              ref.invalidate(dettesEnRetardProvider);
                            }
                          },
                        ),
                      FilledButton.tonal(
                        onPressed: () => encaisserEspeces(context, ref, d.chauffeurId, d.restant),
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

/// Dialogue d'encaissement en espèces (clé d'idempotence fixée à l'ouverture du dialogue).
Future<void> encaisserEspeces(BuildContext context, WidgetRef ref, String chauffeurId, int suggestion) async {
  final montant = TextEditingController(text: '$suggestion');
  final reference = TextEditingController();
  final cle = PartenaireApi.nouvelleCle();
  final confirme = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      title: const Text('Encaisser en espèces'),
      content: Column(mainAxisSize: MainAxisSize.min, children: [
        TextField(
          controller: montant,
          keyboardType: TextInputType.number,
          inputFormatters: [FilteringTextInputFormatter.digitsOnly],
          decoration: const InputDecoration(labelText: 'Montant', suffixText: 'FCFA'),
        ),
        TextField(controller: reference, decoration: const InputDecoration(labelText: 'N° de reçu (facultatif)')),
      ]),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
        FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Encaisser')),
      ],
    ),
  );
  final valeur = int.tryParse(montant.text);
  if (confirme != true || valeur == null || valeur <= 0 || !context.mounted) return;
  final ok = await executer(
    context,
    () => ref.read(apiProvider).encaisserEspeces(chauffeurId, valeur,
        reference: reference.text.trim().isEmpty ? null : reference.text.trim(), cle: cle),
    succes: '${fcfa(valeur)} encaissés',
  );
  if (ok) {
    ref.invalidate(dettesEnRetardProvider);
    ref.invalidate(ficheChauffeurProvider(chauffeurId));
  }
}
