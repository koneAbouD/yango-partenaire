import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/network/api_client.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../avance/presentation/providers/avance_providers.dart';
import '../../../avance/presentation/widgets/pastille_statut.dart';
import '../../../remboursement/presentation/providers/remboursement_providers.dart';
import '../../../remboursement/presentation/widgets/encaissement_especes_dialog.dart';
import '../../../situation/domain/entities/situation_chauffeur.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../providers/chauffeur_providers.dart';

/// Fiche chauffeur : situation, historique, actions (avance, encaissement, paramètres de crédit).
class FicheChauffeurPage extends ConsumerWidget {
  const FicheChauffeurPage({super.key, required this.chauffeurId});

  final String chauffeurId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final fiche = ref.watch(ficheChauffeurProvider(chauffeurId));
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    void rafraichir() => ref.invalidate(ficheChauffeurProvider(chauffeurId));
    return Asynchrone(
      valeur: fiche,
      reessayer: rafraichir,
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
              onPressed: s.bloque ? null : () => _avancePour(context, ref, s, rafraichir),
              icon: const Icon(Icons.bolt),
              label: const Text('Saisir une avance'),
            ),
            FilledButton.tonalIcon(
              onPressed: s.encours <= 0
                  ? null
                  : () async {
                      if (await encaisserEspeces(
                          context, ref.read(remboursementRepositoryProvider), chauffeurId, s.encours)) {
                        rafraichir();
                      }
                    },
              icon: const Icon(Icons.payments_outlined),
              label: const Text('Encaisser en espèces'),
            ),
            if (admin)
              OutlinedButton.icon(
                onPressed: () => _parametresCredit(context, ref, c, rafraichir),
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
                      if (await executer(context, () => ref.read(avanceRepositoryProvider).annuler(a.id, motif).ouEchec(),
                          succes: 'Remise enregistrée')) {
                        rafraichir();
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

  Future<void> _avancePour(BuildContext context, WidgetRef ref, SituationChauffeur s, VoidCallback rafraichir) async {
    final montant = TextEditingController();
    final cle = ApiClient.nouvelleCle();
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Saisir une avance'),
        content: TextField(
          controller: montant,
          keyboardType: TextInputType.number,
          inputFormatters: [FilteringTextInputFormatter.digitsOnly],
          decoration: InputDecoration(
              labelText: 'Montant', suffixText: 'FCFA', helperText: 'Disponible : ${fcfa(s.creditDisponible)}'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Enregistrer')),
        ],
      ),
    );
    final valeur = int.tryParse(montant.text);
    if (ok != true || valeur == null || !context.mounted) return;
    if (await executer(context,
        () => ref.read(avanceRepositoryProvider).demanderPour(chauffeurId, valeur, cle: cle).ouEchec(),
        succes: 'Avance enregistrée')) {
      rafraichir();
    }
  }

  Future<void> _parametresCredit(BuildContext context, WidgetRef ref, FicheChauffeur c, VoidCallback rafraichir) async {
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
        () => ref
            .read(chauffeurRepositoryProvider)
            .modifierCredit(c.id, plafondPersonnalise: int.tryParse(plafond.text), retenueAutorisee: retenue)
            .ouEchec(),
        succes: 'Paramètres enregistrés')) {
      rafraichir();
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
