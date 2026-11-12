import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/gains.dart';
import '../providers/prospection_providers.dart';

String _moisPrecedent() {
  final maintenant = DateTime.now();
  final precedent = DateTime(maintenant.year, maintenant.month - 1);
  return '${precedent.year}-${precedent.month.toString().padLeft(2, '0')}';
}

/// Relevés mensuels des prospecteurs (administrateur) : calcul, validation, paiement.
class CommissionsPage extends ConsumerStatefulWidget {
  const CommissionsPage({super.key});

  @override
  ConsumerState<CommissionsPage> createState() => _CommissionsPageState();
}

class _CommissionsPageState extends ConsumerState<CommissionsPage> {
  String _mois = _moisPrecedent();

  @override
  Widget build(BuildContext context) {
    final releves = ref.watch(relevesDuMoisProvider(_mois));
    final prospecteurs = {for (final p in ref.watch(prospecteursProvider).valueOrNull ?? const <Prospecteur>[]) p.id: p.nom};
    final repository = ref.read(prospectionRepositoryProvider);
    return Column(children: [
      Padding(
        padding: const EdgeInsets.all(12),
        child: Row(children: [
          SizedBox(
            width: 140,
            child: TextFormField(
              initialValue: _mois,
              decoration: const InputDecoration(labelText: 'Mois (AAAA-MM)'),
              onFieldSubmitted: (v) => setState(() => _mois = v.trim()),
            ),
          ),
          const SizedBox(width: 12),
          FilledButton.icon(
            icon: const Icon(Icons.calculate_outlined),
            label: const Text('Calculer'),
            onPressed: () async {
              if (await executer(context, () => repository.calculerCommissions(_mois).ouEchec(),
                  succes: 'Relevés de $_mois calculés')) {
                ref.invalidate(relevesDuMoisProvider(_mois));
              }
            },
          ),
        ]),
      ),
      Expanded(
        child: Asynchrone(
          valeur: releves,
          reessayer: () => ref.invalidate(relevesDuMoisProvider(_mois)),
          donnees: (liste) => liste.isEmpty
              ? const Center(child: Text('Aucun relevé pour ce mois'))
              : ListView(children: [
                  for (final r in liste)
                    ExpansionTile(
                      title: Text('${prospecteurs[r.prospecteurId] ?? r.prospecteurId} · ${fcfa(r.total)}'),
                      subtitle: Text(r.statut),
                      trailing: _Actions(releve: r, mois: _mois),
                      children: [
                        for (final l in r.lignes)
                          ListTile(dense: true, title: Text(l.libelle), subtitle: Text(l.detail ?? ''),
                              trailing: Text(fcfa(l.montant))),
                      ],
                    ),
                ]),
        ),
      ),
    ]);
  }
}

class _Actions extends ConsumerWidget {
  const _Actions({required this.releve, required this.mois});

  final Releve releve;
  final String mois;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final repository = ref.read(prospectionRepositoryProvider);
    return switch (releve.statut) {
      'CALCULE' => TextButton(
          onPressed: () async {
            if (await executer(context, () => repository.validerReleve(releve.id).ouEchec(), succes: 'Relevé validé')) {
              ref.invalidate(relevesDuMoisProvider(mois));
            }
          },
          child: const Text('Valider'),
        ),
      'VALIDE' when releve.total > 0 => TextButton(
          onPressed: () async {
            final canal = await showDialog<String>(
              context: context,
              builder: (context) => SimpleDialog(title: const Text('Payer par'), children: [
                for (final c in ['ESPECES', 'WAVE', 'ORANGE', 'MTN', 'MOOV'])
                  SimpleDialogOption(onPressed: () => Navigator.pop(context, c), child: Text(c)),
              ]),
            );
            if (canal == null || !context.mounted) return;
            if (await executer(context, () => repository.payerReleve(releve.id, canal, null).ouEchec(),
                succes: 'Paiement enregistré')) {
              ref.invalidate(relevesDuMoisProvider(mois));
            }
          },
          child: const Text('Payer'),
        ),
      _ => const SizedBox.shrink(),
    };
  }
}
