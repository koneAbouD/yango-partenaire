import 'package:flutter/material.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/widgets/logo_application.dart';
import '../../../../core/widgets/ui_premium.dart';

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
        'Partenaire TMK',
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
Future<bool> confirmerDeconnexion(BuildContext context) => confirmerPremium(
      context,
      titre: 'Se déconnecter ?',
      icone: Icons.lock_outline_rounded,
      sujet: 'Vous gardez votre code',
      detail: 'Votre code d\'accès vous sera redemandé à la prochaine connexion.',
      action: 'Se déconnecter',
      iconeAction: Icons.logout_rounded,
    );
