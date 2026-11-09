import 'package:api_client/api_client.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../commun/format.dart';
import '../commun/widgets.dart';
import '../providers.dart';
import 'donnees_chauffeur.dart';

const _montantMinimum = 500;
const _suggestions = [2000, 5000, 10000, 20000];

/// Demande de recharge : montant borné par le crédit disponible.
class RechargePage extends ConsumerStatefulWidget {
  const RechargePage({super.key});

  @override
  ConsumerState<RechargePage> createState() => _RechargePageState();
}

class _RechargePageState extends ConsumerState<RechargePage> {
  final _montant = TextEditingController();

  /// Conservée pendant tout l'écran : une nouvelle tentative après une coupure ne crée pas de doublon.
  final _cle = PartenaireApi.nouvelleCle();
  bool _envoi = false;

  @override
  void dispose() {
    _montant.dispose();
    super.dispose();
  }

  String? _valider(int? montant, int disponible) {
    if (montant == null) return 'Saisissez un montant';
    if (montant < _montantMinimum) return 'Minimum ${fcfa(_montantMinimum)}';
    if (montant > disponible) return 'Maximum ${fcfa(disponible)}';
    return null;
  }

  Future<void> _envoyer(int montant) async {
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Confirmer la recharge'),
        content: Text('Recharger votre solde Yango de ${fcfa(montant)} ? '
            'Ce montant sera à rembourser selon votre échéancier.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Confirmer')),
        ],
      ),
    );
    if (confirme != true || !mounted) return;
    setState(() => _envoi = true);
    Avance? avance;
    final ok = await executer(context, () async {
      avance = await ref.read(apiProvider).demanderAvance(montant, cle: _cle);
    });
    if (!mounted) return;
    setState(() => _envoi = false);
    if (ok && avance != null) {
      ref.invalidate(maSituationProvider);
      context.pushReplacement('/chauffeur/avances/${avance!.id}');
    }
  }

  @override
  Widget build(BuildContext context) {
    final situation = ref.watch(maSituationProvider);
    return Scaffold(
      appBar: AppBar(title: const Text('Demander une recharge')),
      body: Asynchrone(
        valeur: situation,
        reessayer: () => ref.invalidate(maSituationProvider),
        donnees: (s) {
          final saisi = int.tryParse(_montant.text);
          final erreur = _montant.text.isEmpty ? null : _valider(saisi, s.creditDisponible);
          return ListView(padding: const EdgeInsets.all(16), children: [
            Text('Crédit disponible : ${fcfa(s.creditDisponible)}', style: Theme.of(context).textTheme.titleMedium),
            const SizedBox(height: 16),
            TextField(
              key: const Key('champ-montant'),
              controller: _montant,
              keyboardType: TextInputType.number,
              inputFormatters: [FilteringTextInputFormatter.digitsOnly],
              decoration: InputDecoration(labelText: 'Montant', suffixText: 'FCFA', errorText: erreur),
              onChanged: (_) => setState(() {}),
            ),
            const SizedBox(height: 12),
            Wrap(spacing: 8, children: [
              for (final m in _suggestions.where((m) => m <= s.creditDisponible))
                ActionChip(label: Text(fcfa(m)), onPressed: () => setState(() => _montant.text = '$m')),
              if (s.creditDisponible >= _montantMinimum)
                ActionChip(
                  label: const Text('Maximum'),
                  onPressed: () => setState(() => _montant.text = '${s.creditDisponible}'),
                ),
            ]),
            const SizedBox(height: 24),
            FilledButton(
              key: const Key('bouton-envoyer'),
              onPressed: _envoi || saisi == null || _valider(saisi, s.creditDisponible) != null
                  ? null
                  : () => _envoyer(saisi),
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
              child: _envoi
                  ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Text('Demander la recharge'),
            ),
          ]);
        },
      ),
    );
  }
}

/// Suivi « recharge en cours / effectuée » d'une avance.
class SuiviAvancePage extends ConsumerWidget {
  const SuiviAvancePage({super.key, required this.avanceId});

  final String avanceId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final suivi = ref.watch(suiviAvanceProvider(avanceId));
    return Scaffold(
      appBar: AppBar(title: const Text('Ma recharge')),
      body: Asynchrone(
        valeur: suivi,
        reessayer: () => ref.invalidate(suiviAvanceProvider(avanceId)),
        donnees: (a) {
          final (icone, titre, detail) = switch (a.statut) {
            StatutAvance.demandee => (Icons.hourglass_top, 'Demande envoyée', 'Un gestionnaire va valider votre demande.'),
            StatutAvance.validee || StatutAvance.rechargeEnCours =>
              (Icons.sync, 'Recharge en cours', 'Votre solde Yango va être crédité dans quelques instants.'),
            StatutAvance.refusee => (Icons.cancel_outlined, 'Demande refusée', a.motifRefus ?? ''),
            StatutAvance.echecRecharge =>
              (Icons.error_outline, 'Recharge non effectuée', 'Aucune dette n\'a été créée. Contactez votre gestionnaire.'),
            _ => (
                Icons.check_circle_outline,
                'Recharge effectuée',
                a.dateEcheance == null ? '' : 'À rembourser avant le ${dateHeure(a.dateEcheance!)}.'
              ),
          };
          return Center(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(mainAxisSize: MainAxisSize.min, children: [
                Icon(icone, size: 64),
                const SizedBox(height: 16),
                Text(titre, style: Theme.of(context).textTheme.headlineSmall),
                const SizedBox(height: 8),
                Text(fcfa(a.montant), style: Theme.of(context).textTheme.titleLarge),
                const SizedBox(height: 8),
                Text(detail, textAlign: TextAlign.center),
                if (a.statut == StatutAvance.rechargeEnCours) ...[
                  const SizedBox(height: 16),
                  const LinearProgressIndicator(),
                ],
                const SizedBox(height: 24),
                FilledButton(onPressed: () => context.go('/chauffeur'), child: const Text('Retour à l\'accueil')),
              ]),
            ),
          );
        },
      ),
    );
  }
}
