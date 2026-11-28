import 'package:flutter/material.dart';

/// Logo de l'application, repris de VTC Manager.
///
/// L'image d'origine (`logo_tmk_icon.png`, carrée, sur fond blanc opaque) est conservée comme source ; l'application
/// affiche `logo_tmk_detoure.png`, qui en dérive : le blanc y est devenu transparence (« couleur vers alpha »,
/// l'inverse exact du mélange sur blanc) et les marges sont rognées. Le logo prend ainsi la couleur de n'importe
/// quel fond : page crème, carte blanche, dégradé des écrans de code, boîte de dialogue.
class LogoApplication extends StatelessWidget {
  const LogoApplication({super.key, this.hauteur = 96});

  static const chemin = 'assets/images/logo_tmk_detoure.png';

  /// Proportion de l'image rognée (875 × 517).
  static const proportion = 875 / 517;

  final double hauteur;

  @override
  Widget build(BuildContext context) => Image.asset(
        chemin,
        key: const Key('logo-application'),
        height: hauteur,
        width: hauteur * proportion,
        fit: BoxFit.contain,
        // Repli si l'image manque.
        errorBuilder: (_, _, _) =>
            Icon(Icons.local_taxi_rounded, size: hauteur * 0.75, color: Theme.of(context).colorScheme.primary),
      );
}
