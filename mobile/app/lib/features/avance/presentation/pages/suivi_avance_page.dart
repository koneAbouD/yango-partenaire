import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/statut_avance.dart';
import '../providers/avance_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Suivi « recharge en cours / effectuée » d'une avance.
class SuiviAvancePage extends ConsumerWidget {
  const SuiviAvancePage({super.key, required this.avanceId});

  final String avanceId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final suivi = ref.watch(suiviAvanceProvider(avanceId));
    return Scaffold(
      appBar: const AppHeader(title: 'Ma recharge'),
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
