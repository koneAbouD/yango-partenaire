import 'package:flutter/material.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/widgets/logo_application.dart';

/// Couleurs des écrans de code, dans la matière de la connexion et des réglages : touches et cases blanches sur le
/// fond crème, case saisie jaune pâle, accents brun doré. Tirées du thème (graine jaune Yango).
PinTheme themeCode(BuildContext context) {
  final scheme = Theme.of(context).colorScheme;
  return PinTheme(
    accent: scheme.primary,
    digit: scheme.onSurface,
    border: scheme.outlineVariant.withValues(alpha: 0.6),
    filled: scheme.primary,
    error: scheme.error,
    fill: scheme.surfaceContainerLowest,
    tint: scheme.primaryContainer,
  );
}

/// Marque affichée en tête des écrans de code d'accès.
class MarqueCode extends StatelessWidget {
  const MarqueCode({super.key});

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(mainAxisSize: MainAxisSize.min, children: [
      const LogoApplication(hauteur: 60),
      const SizedBox(height: 10),
      Text(
        'Partenaire Yango',
        style: theme.textTheme.titleSmall?.copyWith(
          fontWeight: FontWeight.w700,
          letterSpacing: 0.3,
          color: theme.colorScheme.onSurfaceVariant,
        ),
      ),
    ]);
  }
}

/// Confirmation commune aux écrans de code : la déconnexion garde le code, redemandé à la prochaine connexion.
Future<bool> confirmerDeconnexion(BuildContext context) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Se déconnecter ?'),
        content: const Text('Vous gardez votre code d\'accès : il vous sera redemandé à la prochaine connexion.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Se déconnecter')),
        ],
      ),
    ) ??
    false;
