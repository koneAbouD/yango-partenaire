import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/situation_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Moyens de remboursement disponibles au lot 1 (mobile money au lot 4).
class RembourserPage extends ConsumerWidget {
  const RembourserPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final situation = ref.watch(maSituationProvider);
    return Scaffold(
      appBar: const AppHeader(title: 'Rembourser'),
      body: Asynchrone(
        valeur: situation,
        reessayer: () => ref.invalidate(maSituationProvider),
        donnees: (s) => ListView(padding: const EdgeInsets.all(16), children: [
          Text('Reste à rembourser : ${fcfa(s.encours)}', style: Theme.of(context).textTheme.titleMedium),
          const SizedBox(height: 16),
          const Card(
            child: ListTile(
              leading: Icon(Icons.storefront_outlined),
              title: Text('En espèces'),
              subtitle: Text('Auprès de votre gestionnaire, qui vous remet un reçu. '
                  'Le paiement est imputé sur l\'échéance la plus ancienne.'),
            ),
          ),
          Card(
            child: ListTile(
              leading: const Icon(Icons.autorenew),
              title: const Text('Retenue sur le solde Yango'),
              subtitle: Text(s.retenueAutomatiqueActive
                  ? 'Active : à l\'échéance, le montant dû est prélevé sur vos gains en vous laissant un solde '
                      'suffisant pour continuer à travailler.'
                  : 'Non activée. Elle nécessite votre accord écrit dans la convention d\'avance.'),
            ),
          ),
          const Card(
            child: ListTile(
              leading: Icon(Icons.phone_android),
              title: Text('Mobile money'),
              subtitle: Text('Wave, Orange Money, MTN MoMo, Moov Money : bientôt disponible.'),
              enabled: false,
            ),
          ),
        ]),
      ),
    );
  }
}
