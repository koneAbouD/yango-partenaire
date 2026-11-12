import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/prospection_providers.dart';

/// Fiches des prospecteurs. Le compte de connexion est créé dans Keycloak avec le même téléphone.
class ProspecteursPage extends ConsumerWidget {
  const ProspecteursPage({super.key});

  Future<void> _creer(BuildContext context, WidgetRef ref) async {
    final nom = TextEditingController();
    final telephone = TextEditingController();
    var type = 'INDEPENDANT';
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => StatefulBuilder(
        builder: (context, setState) => AlertDialog(
          title: const Text('Nouveau prospecteur'),
          content: Column(mainAxisSize: MainAxisSize.min, children: [
            TextField(controller: nom, decoration: const InputDecoration(labelText: 'Nom')),
            TextField(controller: telephone, decoration: const InputDecoration(labelText: 'Téléphone')),
            DropdownButton<String>(
              value: type,
              items: const [
                DropdownMenuItem(value: 'INDEPENDANT', child: Text('Indépendant')),
                DropdownMenuItem(value: 'SALARIE', child: Text('Salarié')),
              ],
              onChanged: (v) => setState(() => type = v!),
            ),
          ]),
          actions: [
            TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
            FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Créer')),
          ],
        ),
      ),
    );
    if (ok != true || !context.mounted) return;
    if (await executer(context,
        () => ref.read(prospectionRepositoryProvider).creerProspecteur(nom.text.trim(), telephone.text.trim(), type).ouEchec(),
        succes: 'Prospecteur créé')) {
      ref.invalidate(prospecteursProvider);
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final prospecteurs = ref.watch(prospecteursProvider);
    return Scaffold(
      floatingActionButton: FloatingActionButton.extended(
          onPressed: () => _creer(context, ref), icon: const Icon(Icons.add), label: const Text('Prospecteur')),
      body: Asynchrone(
        valeur: prospecteurs,
        reessayer: () => ref.invalidate(prospecteursProvider),
        donnees: (liste) => ListView.separated(
          itemCount: liste.length,
          separatorBuilder: (_, _) => const Divider(height: 1),
          itemBuilder: (context, i) => ListTile(
            title: Text(liste[i].nom),
            subtitle: Text('${liste[i].telephone} · ${liste[i].type == 'SALARIE' ? 'Salarié' : 'Indépendant'}'),
            trailing: Text(liste[i].statut),
          ),
        ),
      ),
    );
  }
}
