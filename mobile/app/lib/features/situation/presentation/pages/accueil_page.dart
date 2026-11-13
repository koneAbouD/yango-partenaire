import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/situation_chauffeur.dart';
import '../providers/situation_providers.dart';
import '../../../auth/presentation/providers/auth_controller.dart';

/// Accueil chauffeur (section 10) : dette, crédit disponible, prochaine échéance, retenue automatique, niveau.
class AccueilChauffeurPage extends ConsumerWidget {
  const AccueilChauffeurPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final situation = ref.watch(maSituationProvider);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Mon compte'),
        actions: [
          IconButton(
            tooltip: 'Notifications',
            icon: const Icon(Icons.notifications_outlined),
            onPressed: () => context.push('/chauffeur/notifications'),
          ),
          IconButton(
            tooltip: 'Connexion et sécurité',
            icon: const Icon(Icons.shield_outlined),
            onPressed: () => context.push('/securite'),
          ),
          IconButton(
            tooltip: 'Se déconnecter',
            icon: const Icon(Icons.logout),
            onPressed: () => ref.read(authControllerProvider.notifier).deconnecter(),
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(maSituationProvider.future),
        child: Asynchrone(
          valeur: situation,
          reessayer: () => ref.invalidate(maSituationProvider),
          donnees: (s) => ListView(padding: const EdgeInsets.all(16), children: [
            Text('Bonjour ${s.nom}', style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 4),
            Row(children: [
              const Icon(Icons.workspace_premium, size: 18),
              const SizedBox(width: 4),
              Text('Niveau ${niveau(s.niveau)}'),
              if (s.soldeYango != null) ...[
                const Spacer(),
                Text('Solde Yango : ${fcfa(s.soldeYango!)}'),
              ],
            ]),
            const SizedBox(height: 16),
            _CarteCredit(situation: s),
            const SizedBox(height: 12),
            _CarteDette(situation: s),
            const SizedBox(height: 12),
            if (s.bloque) _CarteBlocage(motifs: s.motifsBlocage),
            const SizedBox(height: 12),
            FilledButton.icon(
              key: const Key('bouton-recharge'),
              onPressed: s.bloque || s.creditDisponible <= 0 ? null : () => context.push('/chauffeur/recharge'),
              icon: const Icon(Icons.bolt),
              label: const Text('Demander une recharge'),
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
            ),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              key: const Key('bouton-fidelite'),
              onPressed: () => context.push('/chauffeur/fidelite'),
              icon: const Icon(Icons.workspace_premium_outlined),
              label: const Text('Ma fidélité : points, défis, parrainage'),
              style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
            ),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              onPressed: () => context.push('/chauffeur/historique'),
              icon: const Icon(Icons.history),
              label: const Text('Historique'),
              style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
            ),
            const SizedBox(height: 8),
            OutlinedButton.icon(
              onPressed: () => context.push('/chauffeur/rembourser'),
              icon: const Icon(Icons.payments_outlined),
              label: const Text('Rembourser'),
              style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
            ),
          ]),
        ),
      ),
    );
  }
}

class _CarteCredit extends StatelessWidget {
  const _CarteCredit({required this.situation});

  final SituationChauffeur situation;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final utilise = situation.plafond == 0 ? 0.0 : (situation.encours + situation.enAttente) / situation.plafond;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text('Crédit disponible', style: theme.textTheme.labelLarge),
          Text(fcfa(situation.creditDisponible),
              key: const Key('credit-disponible'),
              style: theme.textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.bold)),
          const SizedBox(height: 8),
          LinearProgressIndicator(value: utilise.clamp(0, 1).toDouble(), minHeight: 8),
          const SizedBox(height: 4),
          Text('Plafond ${fcfa(situation.plafond)}', style: theme.textTheme.bodySmall),
          if (situation.enAttente > 0)
            Text('Recharge en cours : ${fcfa(situation.enAttente)}', style: theme.textTheme.bodySmall),
        ]),
      ),
    );
  }
}

class _CarteDette extends StatelessWidget {
  const _CarteDette({required this.situation});

  final SituationChauffeur situation;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final echeance = situation.prochaineEcheance;
    final enRetard = echeance != null && echeance.isBefore(DateTime.now());
    return Card(
      color: enRetard ? theme.colorScheme.errorContainer : null,
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text('Dette en cours', style: theme.textTheme.labelLarge),
          Text(fcfa(situation.encours), style: theme.textTheme.headlineSmall),
          if (echeance != null) ...[
            const SizedBox(height: 8),
            Text(
              enRetard
                  ? 'En retard depuis le ${dateHeure(echeance)} : ${fcfa(situation.montantProchaineEcheance)}'
                  : 'Prochaine échéance : ${fcfa(situation.montantProchaineEcheance)} avant le ${dateHeure(echeance)}',
            ),
          ],
          const SizedBox(height: 8),
          Row(children: [
            Icon(situation.retenueAutomatiqueActive ? Icons.autorenew : Icons.block, size: 16),
            const SizedBox(width: 4),
            Expanded(
              child: Text(
                situation.retenueAutomatiqueActive
                    ? 'Retenue automatique active sur votre solde Yango'
                    : 'Retenue automatique non activée',
                style: theme.textTheme.bodySmall,
              ),
            ),
          ]),
        ]),
      ),
    );
  }
}

class _CarteBlocage extends StatelessWidget {
  const _CarteBlocage({required this.motifs});

  final List<String> motifs;

  @override
  Widget build(BuildContext context) => Card(
        color: Theme.of(context).colorScheme.errorContainer,
        child: ListTile(
          leading: const Icon(Icons.lock_outline),
          title: const Text('Nouvelles recharges bloquées'),
          subtitle: Text(motifs.join('\n')),
        ),
      );
}
