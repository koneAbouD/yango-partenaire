import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/recouvrement_providers.dart';

String _taux(double? valeur) => valeur == null ? '—' : '${valeur.toStringAsFixed(1)} %';

/// Indicateurs du recouvrement (administrateur).
class TableauDeBordPage extends ConsumerWidget {
  const TableauDeBordPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final tableau = ref.watch(tableauDeBordProvider);
    return Asynchrone(
      valeur: tableau,
      reessayer: () => ref.invalidate(tableauDeBordProvider),
      donnees: (t) => ListView(padding: const EdgeInsets.all(16), children: [
        Wrap(spacing: 12, runSpacing: 12, children: [
          _Tuile('Encours total', fcfa(t.encoursTotal)),
          _Tuile('Encours en retard', fcfa(t.encoursEnRetard)),
          _Tuile('Recouvrement 7 j', _taux(t.tauxRecouvrement7j)),
          _Tuile('Recouvrement 30 j', _taux(t.tauxRecouvrement30j)),
          _Tuile('Part retenue auto (30 j)', _taux(t.partRetenue30j)),
          _Tuile('Délai moyen', t.delaiMoyenHeures == null ? '—' : '${t.delaiMoyenHeures!.toStringAsFixed(0)} h'),
          _Tuile('Avances à valider', '${t.avancesAValider}'),
          _Tuile('Recharges en échec (30 j)', '${t.rechargesEnEchec30j}'),
        ]),
        const SizedBox(height: 24),
        Text('Retards par ancienneté', style: Theme.of(context).textTheme.titleMedium),
        _Ligne('1 à 3 jours', fcfa(t.retard1a3)),
        _Ligne('4 à 15 jours', fcfa(t.retard4a15)),
        _Ligne('16 à 30 jours', fcfa(t.retard16a30)),
        _Ligne('Plus de 30 jours', fcfa(t.retardPlus30)),
        const SizedBox(height: 24),
        Text('Top 10 des débiteurs', style: Theme.of(context).textTheme.titleMedium),
        for (final d in t.topDebiteurs) _Ligne(d.nom, fcfa(d.encours)),
      ]),
    );
  }
}

class _Tuile extends StatelessWidget {
  const _Tuile(this.libelle, this.valeur);

  final String libelle;
  final String valeur;

  @override
  Widget build(BuildContext context) => SizedBox(
        width: 220,
        child: Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(libelle, style: Theme.of(context).textTheme.labelMedium),
              const SizedBox(height: 4),
              Text(valeur, style: Theme.of(context).textTheme.headlineSmall),
            ]),
          ),
        ),
      );
}

class _Ligne extends StatelessWidget {
  const _Ligne(this.libelle, this.valeur);

  final String libelle;
  final String valeur;

  @override
  Widget build(BuildContext context) =>
      ListTile(dense: true, contentPadding: EdgeInsets.zero, title: Text(libelle), trailing: Text(valeur));
}
