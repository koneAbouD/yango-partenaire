import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../providers/notification_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Notifications push reçues par le chauffeur.
class NotificationsPage extends ConsumerWidget {
  const NotificationsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final notifications = ref.watch(mesNotificationsProvider);
    return Scaffold(
      appBar: const AppHeader(title: 'Notifications'),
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
