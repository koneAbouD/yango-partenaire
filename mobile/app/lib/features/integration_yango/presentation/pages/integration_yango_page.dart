import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/integration_yango_providers.dart';

/// État des synchronisations Yango et opérations à vérifier (section 10, « intégration Yango »).
class IntegrationYangoPage extends ConsumerWidget {
  const IntegrationYangoPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final etat = ref.watch(etatIntegrationProvider);
    final repository = ref.read(integrationYangoRepositoryProvider);
    return Asynchrone(
      valeur: etat,
      reessayer: () => ref.invalidate(etatIntegrationProvider),
      donnees: (e) => ListView(padding: const EdgeInsets.all(16), children: [
        Text('Synchronisations', style: Theme.of(context).textTheme.titleMedium),
        for (final f in e.flux)
          ListTile(
            contentPadding: EdgeInsets.zero,
            leading: Icon(f.enErreur ? Icons.error_outline : Icons.check_circle_outline),
            title: Text(f.flux),
            subtitle: Text([
              'Dernier succès : ${f.dernierSucces == null ? 'jamais' : dateHeure(f.dernierSucces!)}',
              if (f.derniereErreur != null) 'Dernière erreur : ${f.derniereErreur}',
            ].join('\n')),
            trailing: TextButton(
              onPressed: () => executer(context, () => repository.forcerSynchronisation(f.flux).ouEchec(),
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
            trailing: o.relancable
                ? TextButton(
                    onPressed: () async {
                      if (await executer(context, () => repository.relancer(o.id).ouEchec(),
                          succes: 'Opération relancée')) {
                        ref.invalidate(etatIntegrationProvider);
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
