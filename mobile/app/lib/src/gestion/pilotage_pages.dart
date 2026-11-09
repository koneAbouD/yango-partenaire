import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../commun/format.dart';
import '../commun/widgets.dart';
import '../providers.dart';
import 'donnees_gestion.dart';

String _taux(double? valeur) => valeur == null ? '—' : '${valeur.toStringAsFixed(1)} %';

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

class AlertesPage extends ConsumerWidget {
  const AlertesPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final alertes = ref.watch(alertesProvider);
    return RefreshIndicator(
      onRefresh: () => ref.refresh(alertesProvider.future),
      child: Asynchrone(
        valeur: alertes,
        reessayer: () => ref.invalidate(alertesProvider),
        donnees: (liste) => liste.isEmpty
            ? ListView(children: const [SizedBox(height: 120), Center(child: Text('Aucune alerte'))])
            : ListView.separated(
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) {
                  final a = liste[i];
                  return ListTile(
                    title: Text(a.titre),
                    subtitle: Text('${a.contenu}\n${dateHeure(a.creeLe)}'),
                    isThreeLine: true,
                    trailing: IconButton(
                      tooltip: 'Marquer comme lue',
                      icon: const Icon(Icons.done),
                      onPressed: () async {
                        if (await executer(context, () => ref.read(apiProvider).marquerAlerteLue(a.id))) {
                          ref.invalidate(alertesProvider);
                        }
                      },
                    ),
                  );
                },
              ),
      ),
    );
  }
}

/// État des synchronisations Yango et opérations en échec (section 10, « intégration Yango »).
class IntegrationYangoPage extends ConsumerWidget {
  const IntegrationYangoPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final etat = ref.watch(integrationProvider);
    return Asynchrone(
      valeur: etat,
      reessayer: () => ref.invalidate(integrationProvider),
      donnees: (e) => ListView(padding: const EdgeInsets.all(16), children: [
        Text('Synchronisations', style: Theme.of(context).textTheme.titleMedium),
        for (final f in e.flux)
          ListTile(
            contentPadding: EdgeInsets.zero,
            leading: Icon(
              f.derniereErreur != null && (f.dernierSucces == null || f.derniereErreurLe!.isAfter(f.dernierSucces!))
                  ? Icons.error_outline
                  : Icons.check_circle_outline,
            ),
            title: Text(f.flux),
            subtitle: Text([
              'Dernier succès : ${f.dernierSucces == null ? 'jamais' : dateHeure(f.dernierSucces!)}',
              if (f.derniereErreur != null) 'Dernière erreur : ${f.derniereErreur}',
            ].join('\n')),
            trailing: TextButton(
              onPressed: () => executer(context, () => ref.read(apiProvider).forcerSynchronisation(f.flux),
                  succes: 'Synchronisation lancée'),
              child: const Text('Synchroniser'),
            ),
          ),
        const SizedBox(height: 16),
        Text('Opérations à vérifier', style: Theme.of(context).textTheme.titleMedium),
        if (e.operations.isEmpty) const Padding(padding: EdgeInsets.all(8), child: Text('Aucune')),
        for (final o in e.operations)
          ListTile(
            contentPadding: EdgeInsets.zero,
            title: Text('${o.type} · ${o.montant == null ? '' : fcfa(o.montant!)} · ${o.statut}'),
            subtitle: Text('${dateHeure(o.creeLe)}${o.derniereErreur == null ? '' : '\n${o.derniereErreur}'}'),
            trailing: o.statut == 'ECHEC'
                ? TextButton(
                    onPressed: () async {
                      if (await executer(context, () => ref.read(apiProvider).relancerOperation(o.id),
                          succes: 'Opération relancée')) {
                        ref.invalidate(integrationProvider);
                      }
                    },
                    child: const Text('Relancer'),
                  )
                : null,
          ),
      ]),
    );
  }
}
