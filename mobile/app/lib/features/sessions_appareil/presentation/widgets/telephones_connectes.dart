import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../domain/entities/session_appareil.dart';
import '../providers/session_appareil_providers.dart';

/// Téléphones connectés d'un numéro (ADR 0029) : la gestion ferme la session d'un téléphone perdu, volé ou changé.
class TelephonesConnectes extends ConsumerWidget {
  const TelephonesConnectes({super.key, required this.telephone});

  final String telephone;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final sessions = ref.watch(sessionsAppareilProvider(telephone));
    return Asynchrone(
      valeur: sessions,
      reessayer: () => ref.invalidate(sessionsAppareilProvider(telephone)),
      donnees: (liste) => ListeGestion(
        titre: 'Téléphones connectés',
        sousTitre: 'Le code d\'accès rouvre la session tant qu\'elle est ouverte.',
        vide: 'Aucune connexion par numéro',
        lignes: [for (final s in liste.take(5)) _ligne(context, ref, s)],
      ),
    );
  }

  Widget _ligne(BuildContext context, WidgetRef ref, SessionAppareil s) {
    final scheme = Theme.of(context).colorScheme;
    return LigneGestion(
      key: Key('session-appareil-${s.id}'),
      avatar: AvatarInitiales('',
          icone: s.active ? Icons.smartphone_rounded : Icons.phonelink_erase_rounded,
          couleur: s.active ? scheme.primaryContainer : scheme.surfaceContainerHighest),
      titre: '${s.appareil ?? 'Téléphone'} · ${s.active ? 'ouverte' : 'fermée'}',
      sousTitre: s.active
          ? 'Connecté le ${dateHeure(s.creeLe)} · dernière ouverture le ${dateHeure(s.utiliseeLe)}'
          : 'Connecté le ${dateHeure(s.creeLe)} · ${s.libelleMotif}'
              '${s.revoqueeLe == null ? '' : ' le ${dateHeure(s.revoqueeLe!)}'}',
      trailing: s.active
          ? TextButton(
              key: Key('revoquer-session-${s.id}'),
              onPressed: () => _revoquer(context, ref, s),
              child: const Text('Déconnecter'),
            )
          : null,
    );
  }

  Future<void> _revoquer(BuildContext context, WidgetRef ref, SessionAppareil s) async {
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Déconnecter ce téléphone ?'),
        content: const Text('Le code d\'accès ne rouvrira plus l\'application sur ce téléphone : il faudra se '
            'reconnecter avec le numéro.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Déconnecter')),
        ],
      ),
    );
    if (confirme != true || !context.mounted) return;
    if (await executer(context, () => ref.read(sessionAppareilRepositoryProvider).revoquer(s.id).ouEchec(),
        succes: 'Téléphone déconnecté')) {
      ref.invalidate(sessionsAppareilProvider(telephone));
    }
  }
}
