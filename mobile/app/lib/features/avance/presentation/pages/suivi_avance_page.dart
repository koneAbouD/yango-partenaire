import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/statut_avance.dart';
import '../providers/avance_providers.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/ui_premium.dart';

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
            StatutAvance.demandee => (Icons.hourglass_top_rounded, 'Demande envoyée', 'Un gestionnaire va valider votre demande.'),
            StatutAvance.validee || StatutAvance.rechargeEnCours =>
              (Icons.sync_rounded, 'Recharge en cours', 'Votre solde Yango va être crédité dans quelques instants.'),
            StatutAvance.refusee => (Icons.close_rounded, 'Demande refusée', a.motifRefus ?? ''),
            StatutAvance.echecRecharge =>
              (Icons.error_outline_rounded, 'Recharge non effectuée', 'Aucune dette n\'a été créée. Contactez votre gestionnaire.'),
            _ => (
                Icons.check_rounded,
                'Recharge effectuée',
                a.dateEcheance == null ? '' : 'À rembourser avant le ${dateHeure(a.dateEcheance!)}.'
              ),
          };
          final scheme = Theme.of(context).colorScheme;
          final theme = Theme.of(context);
          final (fond, encre) = switch (a.statut) {
            StatutAvance.refusee || StatutAvance.echecRecharge => (scheme.errorContainer, scheme.onErrorContainer),
            _ => (scheme.primaryContainer, scheme.onPrimaryContainer),
          };
          return Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 440),
                child: CartePremium(
                  padding: const EdgeInsets.fromLTRB(20, 28, 20, 20),
                  child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                    Center(
                      child: Container(
                        width: 76,
                        height: 76,
                        decoration: BoxDecoration(color: fond, shape: BoxShape.circle),
                        child: Icon(icone, size: 38, color: encre),
                      ),
                    ),
                    const SizedBox(height: 18),
                    Text(titre,
                        textAlign: TextAlign.center,
                        style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.4)),
                    const SizedBox(height: 6),
                    Text(fcfa(a.montant),
                        textAlign: TextAlign.center,
                        style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w700, color: scheme.primary)),
                    if (detail.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      Text(detail,
                          textAlign: TextAlign.center,
                          style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant, height: 1.4)),
                    ],
                    if (a.statut == StatutAvance.rechargeEnCours) ...[
                      const SizedBox(height: 18),
                      ClipRRect(borderRadius: BorderRadius.circular(6), child: const LinearProgressIndicator(minHeight: 6)),
                    ],
                    const SizedBox(height: 24),
                    FilledButton(
                      onPressed: () => context.go('/chauffeur'),
                      style: styleBoutonPrincipal(hauteur: 52),
                      child: const Text('Retour à l\'accueil'),
                    ),
                  ]),
                ),
              ),
            ),
          );
        },
      ),
    );
  }
}
