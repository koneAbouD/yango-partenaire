import 'package:api_client/api_client.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../commun/format.dart';
import '../commun/widgets.dart';
import '../providers.dart';
import 'donnees_gestion.dart';
import 'recouvrement_page.dart';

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

/// Fiche chauffeur : situation, historique, actions (avance, encaissement, paramètres de crédit).
class FicheChauffeurPage extends ConsumerWidget {
  const FicheChauffeurPage({super.key, required this.chauffeurId});

  final String chauffeurId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final fiche = ref.watch(ficheChauffeurProvider(chauffeurId));
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    return Asynchrone(
      valeur: fiche,
      reessayer: () => ref.invalidate(ficheChauffeurProvider(chauffeurId)),
      donnees: (donnees) {
        final (c, s, h) = donnees;
        return ListView(padding: const EdgeInsets.all(16), children: [
          Text(c.nomComplet, style: Theme.of(context).textTheme.headlineSmall),
          Text('${c.telephone ?? ''} · ${niveau(s.niveau)} · Yango ${c.workStatusYango ?? '—'}'
              '${c.soldeYango == null ? '' : ' · solde ${fcfa(c.soldeYango!)}'}'),
          const SizedBox(height: 16),
          Wrap(spacing: 12, runSpacing: 12, children: [
            _Indicateur('Encours', fcfa(s.encours)),
            _Indicateur('Plafond', fcfa(s.plafond)),
            _Indicateur('Crédit disponible', fcfa(s.creditDisponible)),
            _Indicateur('En attente', fcfa(s.enAttente)),
            _Indicateur('Retenue auto', s.retenueAutomatiqueActive ? 'Active' : 'Inactive'),
          ]),
          if (s.bloque) ...[
            const SizedBox(height: 12),
            Text('Bloqué : ${s.motifsBlocage.join(' ; ')}', style: TextStyle(color: Theme.of(context).colorScheme.error)),
          ],
          const SizedBox(height: 16),
          Wrap(spacing: 8, runSpacing: 8, children: [
            FilledButton.icon(
              onPressed: s.bloque ? null : () => _avancePour(context, ref, s),
              icon: const Icon(Icons.bolt),
              label: const Text('Saisir une avance'),
            ),
            FilledButton.tonalIcon(
              onPressed: s.encours <= 0 ? null : () => encaisserEspeces(context, ref, chauffeurId, s.encours),
              icon: const Icon(Icons.payments_outlined),
              label: const Text('Encaisser en espèces'),
            ),
            if (admin)
              OutlinedButton.icon(
                onPressed: () => _parametresCredit(context, ref, c),
                icon: const Icon(Icons.tune),
                label: const Text('Paramètres de crédit'),
              ),
          ]),
          const SizedBox(height: 24),
          Text('Avances', style: Theme.of(context).textTheme.titleMedium),
          for (final a in h.avances)
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text('${fcfa(a.montant)} · ${date(a.demandeeLe)}'),
              subtitle: Text(a.statut.ouverte ? 'Reste ${fcfa(a.resteDu)}' : a.statut.libelle),
              trailing: Wrap(spacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
                PastilleStatut(a.statut),
                if (admin && a.statut.ouverte)
                  IconButton(
                    tooltip: 'Remise de dette',
                    icon: const Icon(Icons.money_off),
                    onPressed: () async {
                      final motif = await demanderTexte(context,
                          titre: 'Remise de dette', libelle: 'Motif (un second administrateur devra confirmer)');
                      if (motif == null || !context.mounted) return;
                      if (await executer(context, () => ref.read(apiProvider).annuler(a.id, motif),
                          succes: 'Remise enregistrée')) {
                        ref.invalidate(ficheChauffeurProvider(chauffeurId));
                      }
                    },
                  ),
              ]),
            ),
          const SizedBox(height: 16),
          Text('Remboursements', style: Theme.of(context).textTheme.titleMedium),
          for (final r in h.remboursements)
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(fcfa(r.montant)),
              subtitle: Text('${r.libelleCanal} · ${dateHeure(r.date)}${r.reference == null ? '' : ' · ${r.reference}'}'),
            ),
        ]);
      },
    );
  }

  Future<void> _avancePour(BuildContext context, WidgetRef ref, SituationChauffeur s) async {
    final montant = TextEditingController();
    final cle = PartenaireApi.nouvelleCle();
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Saisir une avance'),
        content: TextField(
          controller: montant,
          keyboardType: TextInputType.number,
          inputFormatters: [FilteringTextInputFormatter.digitsOnly],
          decoration: InputDecoration(labelText: 'Montant', suffixText: 'FCFA',
              helperText: 'Disponible : ${fcfa(s.creditDisponible)}'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Enregistrer')),
        ],
      ),
    );
    final valeur = int.tryParse(montant.text);
    if (ok != true || valeur == null || !context.mounted) return;
    if (await executer(context, () => ref.read(apiProvider).demanderPour(chauffeurId, valeur, cle: cle),
        succes: 'Avance enregistrée')) {
      ref.invalidate(ficheChauffeurProvider(chauffeurId));
    }
  }

  Future<void> _parametresCredit(BuildContext context, WidgetRef ref, FicheChauffeur c) async {
    final plafond = TextEditingController(text: c.plafondPersonnalise?.toString() ?? '');
    var retenue = c.retenueAutorisee;
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => StatefulBuilder(
        builder: (context, setState) => AlertDialog(
          title: const Text('Paramètres de crédit'),
          content: Column(mainAxisSize: MainAxisSize.min, children: [
            TextField(
              controller: plafond,
              keyboardType: TextInputType.number,
              inputFormatters: [FilteringTextInputFormatter.digitsOnly],
              decoration: const InputDecoration(
                  labelText: 'Plafond personnalisé', suffixText: 'FCFA', helperText: 'Vide = plafond du niveau'),
            ),
            SwitchListTile(
              value: retenue,
              onChanged: (v) => setState(() => retenue = v),
              title: const Text('Retenue automatique autorisée'),
              subtitle: const Text('Uniquement si la convention signée le prévoit'),
            ),
          ]),
          actions: [
            TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
            FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Enregistrer')),
          ],
        ),
      ),
    );
    if (ok != true || !context.mounted) return;
    if (await executer(
        context,
        () => ref.read(apiProvider).modifierCredit(c.id,
            plafondPersonnalise: int.tryParse(plafond.text), retenueAutorisee: retenue),
        succes: 'Paramètres enregistrés')) {
      ref.invalidate(ficheChauffeurProvider(chauffeurId));
    }
  }
}

class _Indicateur extends StatelessWidget {
  const _Indicateur(this.libelle, this.valeur);

  final String libelle;
  final String valeur;

  @override
  Widget build(BuildContext context) => SizedBox(
        width: 180,
        child: Card(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(libelle, style: Theme.of(context).textTheme.labelMedium),
              Text(valeur, style: Theme.of(context).textTheme.titleMedium),
            ]),
          ),
        ),
      );
}
