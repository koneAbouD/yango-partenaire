import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../providers/notification_providers.dart';

/// Alertes du back-office (avances à valider, retards, intégration Yango…).
class AlertesPage extends ConsumerWidget {
  const AlertesPage({super.key});

  static IconData _icone(String titre) {
    final t = titre.toLowerCase();
    if (t.contains('connexion')) return Icons.verified_user_outlined;
    if (t.contains('véhicule')) return Icons.directions_car_outlined;
    if (t.contains('avance') || t.contains('recharge')) return Icons.bolt_rounded;
    if (t.contains('inscription') || t.contains('dossier')) return Icons.how_to_reg_outlined;
    if (t.contains('yango') || t.contains('saisie')) return Icons.sync_problem_outlined;
    if (t.contains('retard') || t.contains('contentieux')) return Icons.assignment_late_outlined;
    return Icons.notifications_none_rounded;
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final alertes = ref.watch(alertesProvider);
    return Asynchrone(
      valeur: alertes,
      reessayer: () => ref.invalidate(alertesProvider),
      donnees: (liste) => ContenuGestion(
        onRefresh: () => ref.refresh(alertesProvider.future),
        children: [
          ListeGestion(
            titre: liste.isEmpty ? 'Alertes' : '${liste.length} alerte${liste.length > 1 ? 's' : ''} à traiter',
            sousTitre: liste.isEmpty ? null : 'Marquez une alerte comme lue une fois traitée',
            vide: 'Aucune alerte',
            lignes: [
              for (final a in liste)
                LigneGestion(
                  avatar: AvatarInitiales('', icone: _icone(a.titre)),
                  titre: a.titre,
                  sousTitre: '${a.contenu}\n${dateHeure(a.creeLe)}',
                  lignesSousTitre: 4,
                  trailing: IconButton.filledTonal(
                    tooltip: 'Marquer comme lue',
                    icon: const Icon(Icons.done_rounded),
                    onPressed: () async {
                      if (await executer(
                          context, () => ref.read(notificationRepositoryProvider).marquerLue(a.id).ouEchec())) {
                        ref.invalidate(alertesProvider);
                      }
                    },
                  ),
                ),
            ],
          ),
        ],
      ),
    );
  }
}
