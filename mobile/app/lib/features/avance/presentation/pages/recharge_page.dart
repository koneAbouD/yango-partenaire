import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/network/api_client.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../situation/presentation/providers/situation_providers.dart';
import '../../domain/entities/avance.dart';
import '../providers/avance_providers.dart';
import '../../../../core/widgets/app_header.dart';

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
  final _cle = ApiClient.nouvelleCle();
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
      avance = await ref.read(avanceRepositoryProvider).demander(montant, cle: _cle).ouEchec();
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
      appBar: const AppHeader(title: 'Demander une recharge'),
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
