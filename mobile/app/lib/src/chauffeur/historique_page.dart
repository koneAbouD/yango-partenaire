import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../commun/format.dart';
import '../commun/widgets.dart';
import 'donnees_chauffeur.dart';

/// Historique : avances, remboursements et retenues.
class HistoriquePage extends ConsumerWidget {
  const HistoriquePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final historique = ref.watch(monHistoriqueProvider);
    return DefaultTabController(
      length: 2,
      child: Scaffold(
        appBar: AppBar(
          title: const Text('Historique'),
          bottom: const TabBar(tabs: [Tab(text: 'Avances'), Tab(text: 'Remboursements')]),
        ),
        body: Asynchrone(
          valeur: historique,
          reessayer: () => ref.invalidate(monHistoriqueProvider),
          donnees: (h) => TabBarView(children: [
            h.avances.isEmpty
                ? const Center(child: Text('Aucune avance'))
                : ListView.separated(
                    itemCount: h.avances.length,
                    separatorBuilder: (_, _) => const Divider(height: 1),
                    itemBuilder: (context, i) {
                      final a = h.avances[i];
                      return ListTile(
                        title: Text(fcfa(a.montant)),
                        subtitle: Text('Demandée le ${date(a.demandeeLe)}'
                            '${a.statut.ouverte ? ' · reste ${fcfa(a.resteDu)}' : ''}'),
                        trailing: PastilleStatut(a.statut),
                        onTap: () => context.push('/chauffeur/avances/${a.id}'),
                      );
                    },
                  ),
            h.remboursements.isEmpty
                ? const Center(child: Text('Aucun remboursement'))
                : ListView.separated(
                    itemCount: h.remboursements.length,
                    separatorBuilder: (_, _) => const Divider(height: 1),
                    itemBuilder: (context, i) {
                      final r = h.remboursements[i];
                      return ListTile(
                        leading: Icon(r.canal == 'RETENUE_YANGO' ? Icons.autorenew : Icons.payments_outlined),
                        title: Text(fcfa(r.montant)),
                        subtitle: Text('${r.libelleCanal} · ${dateHeure(r.date)}'),
                      );
                    },
                  ),
          ]),
        ),
      ),
    );
  }
}

/// Moyens de remboursement disponibles au lot 1 (mobile money au lot 4).
class RembourserPage extends ConsumerWidget {
  const RembourserPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final situation = ref.watch(maSituationProvider);
    return Scaffold(
      appBar: AppBar(title: const Text('Rembourser')),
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

class NotificationsPage extends ConsumerWidget {
  const NotificationsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final notifications = ref.watch(mesNotificationsProvider);
    return Scaffold(
      appBar: AppBar(title: const Text('Notifications')),
      body: Asynchrone(
        valeur: notifications,
        reessayer: () => ref.invalidate(mesNotificationsProvider),
        donnees: (liste) => liste.isEmpty
            ? const Center(child: Text('Aucune notification'))
            : ListView.separated(
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) => ListTile(
                  title: Text(liste[i].titre),
                  subtitle: Text('${liste[i].contenu}\n${dateHeure(liste[i].creeLe)}'),
                  isThreeLine: true,
                ),
              ),
      ),
    );
  }
}
