import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';

/// Dossiers des prospecteurs (back-office) : file de validation, créations en cours ou en échec, tous.
class InscriptionsPage extends StatelessWidget {
  const InscriptionsPage({super.key});

  @override
  Widget build(BuildContext context) => const DefaultTabController(
        length: 4,
        child: Column(children: [
          TabBar(isScrollable: true, tabs: [
            Tab(text: 'À valider'),
            Tab(text: 'Création Yango'),
            Tab(text: 'Échecs'),
            Tab(text: 'Tous'),
          ]),
          Expanded(
            child: TabBarView(children: [
              _Liste(StatutInscription.soumise),
              _Liste(StatutInscription.creationEnCours),
              _Liste(StatutInscription.echecCreation),
              _Liste(null),
            ]),
          ),
        ]),
      );
}

class _Liste extends ConsumerWidget {
  const _Liste(this.statut);

  final StatutInscription? statut;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final inscriptions = ref.watch(inscriptionsParStatutProvider(statut));
    return RefreshIndicator(
      onRefresh: () => ref.refresh(inscriptionsParStatutProvider(statut).future),
      child: Asynchrone(
        valeur: inscriptions,
        reessayer: () => ref.invalidate(inscriptionsParStatutProvider(statut)),
        donnees: (liste) => liste.isEmpty
            ? ListView(children: const [SizedBox(height: 120), Center(child: Text('Aucun dossier'))])
            : ListView.separated(
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) {
                  final d = liste[i];
                  return ListTile(
                    leading: d.signauxFraude.isEmpty
                        ? const Icon(Icons.person_outline)
                        : Icon(Icons.warning_amber, color: Colors.red.shade700),
                    title: Text(d.nomComplet),
                    subtitle: Text([
                      d.telephoneMasque,
                      'soumis le ${dateHeure(d.soumiseLe)}',
                      if (!d.documentsComplets) 'photos manquantes',
                      if (d.signauxFraude.isNotEmpty) d.signauxFraude.join(', '),
                    ].join(' · ')),
                    trailing: PastilleInscription(d.statut),
                    onTap: () => context.go('/gestion/inscriptions/${d.id}'),
                  );
                },
              ),
      ),
    );
  }
}
