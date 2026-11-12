import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/chauffeur_providers.dart';

/// Recherche des chauffeurs du parc (back-office).
class ChauffeursPage extends ConsumerStatefulWidget {
  const ChauffeursPage({super.key});

  @override
  ConsumerState<ChauffeursPage> createState() => _ChauffeursPageState();
}

class _ChauffeursPageState extends ConsumerState<ChauffeursPage> {
  String _recherche = '';

  @override
  Widget build(BuildContext context) {
    final resultats = ref.watch(rechercheChauffeursProvider(_recherche));
    return Column(children: [
      Padding(
        padding: const EdgeInsets.all(12),
        child: TextField(
          decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Nom ou téléphone'),
          onSubmitted: (v) => setState(() => _recherche = v.trim()),
        ),
      ),
      Expanded(
        child: Asynchrone(
          valeur: resultats,
          reessayer: () => ref.invalidate(rechercheChauffeursProvider(_recherche)),
          donnees: (liste) => ListView.separated(
            itemCount: liste.length,
            separatorBuilder: (_, _) => const Divider(height: 1),
            itemBuilder: (context, i) {
              final c = liste[i];
              return ListTile(
                title: Text(c.nomComplet.isEmpty ? (c.telephone ?? c.id) : c.nomComplet),
                subtitle: Text('${c.telephone ?? ''} · ${niveau(c.niveau)} · Yango : ${c.workStatusYango ?? '—'}'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => context.go('/gestion/chauffeurs/${c.id}'),
              );
            },
          ),
        ),
      ),
    ]);
  }
}
