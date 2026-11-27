import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../providers/validation_connexion_providers.dart';

/// Accueil prospecteur : appel visible quand des connexions attendent sa validation (rien sinon, ni pendant le
/// chargement, ni en cas d'erreur).
class BandeauConnexionsAValider extends ConsumerWidget {
  const BandeauConnexionsAValider({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final nombre = ref.watch(connexionsAValiderProvider(false)).valueOrNull?.length ?? 0;
    if (nombre == 0) return const SizedBox.shrink();
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Material(
        color: scheme.primary,
        borderRadius: BorderRadius.circular(18),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          key: const Key('bandeau-connexions-a-valider'),
          onTap: () async {
            await context.push('/prospecteur/connexions');
            ref.invalidate(connexionsAValiderProvider(false));
          },
          child: Padding(
            padding: const EdgeInsets.fromLTRB(14, 12, 12, 12),
            child: Row(children: [
              Container(
                width: 40,
                height: 40,
                decoration: BoxDecoration(color: scheme.onPrimary.withValues(alpha: 0.15), shape: BoxShape.circle),
                child: Icon(Icons.verified_user_outlined, color: scheme.onPrimary),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(
                    nombre == 1 ? '1 connexion à valider' : '$nombre connexions à valider',
                    style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimary),
                  ),
                  Text('Un chauffeur attend devant son nouveau téléphone',
                      style: theme.textTheme.bodySmall?.copyWith(color: scheme.onPrimary.withValues(alpha: 0.85))),
                ]),
              ),
              Icon(Icons.chevron_right_rounded, color: scheme.onPrimary),
            ]),
          ),
        ),
      ),
    );
  }
}
