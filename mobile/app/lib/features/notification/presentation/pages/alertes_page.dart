import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/notification_providers.dart';

/// Alertes du back-office (avances à valider, retards, intégration Yango…).
class AlertesPage extends ConsumerWidget {
  const AlertesPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final alertes = ref.watch(alertesProvider);
    return RefreshIndicator(
      onRefresh: () => ref.refresh(alertesProvider.future),
      child: Asynchrone(
        valeur: alertes,
        reessayer: () => ref.invalidate(alertesProvider),
        donnees: (liste) => liste.isEmpty
            ? ListView(children: const [SizedBox(height: 120), Center(child: Text('Aucune alerte'))])
            : ListView.separated(
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) {
                  final a = liste[i];
                  return ListTile(
                    title: Text(a.titre),
                    subtitle: Text('${a.contenu}\n${dateHeure(a.creeLe)}'),
                    isThreeLine: true,
                    trailing: IconButton(
                      tooltip: 'Marquer comme lue',
                      icon: const Icon(Icons.done),
                      onPressed: () async {
                        if (await executer(
                            context, () => ref.read(notificationRepositoryProvider).marquerLue(a.id).ouEchec())) {
                          ref.invalidate(alertesProvider);
                        }
                      },
                    ),
                  );
                },
              ),
      ),
    );
  }
}
