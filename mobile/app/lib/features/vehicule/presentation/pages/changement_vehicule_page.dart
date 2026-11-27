import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../domain/entities/vehicule.dart';
import '../providers/vehicule_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Changement de véhicule (ADR 0016) : le chauffeur saisit la plaque d'un véhicule du parc ; l'ancien est
/// détaché chez Yango, puis le nouveau lié.
class ChangementVehiculePage extends ConsumerStatefulWidget {
  const ChangementVehiculePage({super.key});

  @override
  ConsumerState<ChangementVehiculePage> createState() => _ChangementVehiculePageState();
}

class _ChangementVehiculePageState extends ConsumerState<ChangementVehiculePage> {
  final _plaque = TextEditingController();
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    _plaque.dispose();
    super.dispose();
  }

  Future<void> _changer(Vehicule? actuel) async {
    final plaque = _plaque.text.trim();
    if (plaque.replaceAll(RegExp(r'[^A-Za-z0-9]'), '').isEmpty) {
      setState(() => _erreur = 'Saisissez la plaque du véhicule.');
      return;
    }
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Changer de véhicule'),
        content: Text(
          actuel == null
              ? 'Le véhicule $plaque sera lié à votre compte Yango.'
              : 'Votre véhicule actuel (${actuel.immatriculation ?? actuel.libelle ?? 'sans plaque'}) sera retiré de '
                    'votre compte Yango, puis le véhicule $plaque y sera lié.',
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(
            key: const Key('bouton-confirmer-vehicule'),
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Confirmer'),
          ),
        ],
      ),
    );
    if (confirme != true || !mounted) return;
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    final resultat = await ref.read(vehiculeRepositoryProvider).changer(plaque);
    if (!mounted) return;
    resultat.match(
      (echec) => setState(() {
        _envoi = false;
        _erreur = echec.message;
      }),
      (nouveau) {
        ref.invalidate(monVehiculeProvider);
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(
              'Véhicule changé : ${[nouveau.libelle, nouveau.immatriculation].whereType<String>().join(' — ')}',
            ),
          ),
        );
        context.pop();
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final actuel = ref.watch(monVehiculeProvider).valueOrNull;
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de véhicule'),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          if (actuel != null) ...[
            Text('Véhicule actuel', style: Theme.of(context).textTheme.labelLarge),
            Text([actuel.libelle, actuel.immatriculation].whereType<String>().join(' — ')),
            const SizedBox(height: 24),
          ],
          const Text('Saisissez la plaque d\'immatriculation du véhicule du parc que vous allez conduire.'),
          const SizedBox(height: 16),
          TextField(
            key: const Key('champ-plaque'),
            controller: _plaque,
            autofocus: true,
            textCapitalization: TextCapitalization.characters,
            inputFormatters: [
              FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9 -]')),
              LengthLimitingTextInputFormatter(20),
            ],
            decoration: InputDecoration(
              labelText: 'Plaque d\'immatriculation',
              hintText: '1234 AB 01',
              errorText: _erreur,
            ),
            onSubmitted: (_) => _envoi ? null : _changer(actuel),
          ),
          const SizedBox(height: 24),
          FilledButton.icon(
            key: const Key('bouton-changer-vehicule'),
            onPressed: _envoi ? null : () => _changer(actuel),
            icon: _envoi
                ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.swap_horiz),
            label: const Text('Changer de véhicule'),
            style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
          ),
        ],
      ),
    );
  }
}
