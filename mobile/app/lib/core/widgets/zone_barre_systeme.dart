import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Enveloppe des pages de l'application mobile, affichée bord à bord (Android 15 l'impose) : la barre de
/// navigation du système (gestes ou boutons) est transparente, sans voile de contraste, et laisse voir le fond de
/// la page ; le contenu, lui, s'arrête au-dessus d'elle. Boutons fixés en bas, fins de listes, barres d'onglets et
/// boutons flottants ne passent donc jamais sous la barre système, sans marge à prévoir écran par écran.
///
/// Le haut reste à la charge de l'en-tête (`AppHeader`, `CorpsAuth`, `PinLayout`), qui s'étend sous la barre
/// d'état. Avec le clavier ouvert, la marge du bas disparaît (`MediaQuery.padding`) : le `Scaffold` se réduit
/// déjà de la hauteur du clavier.
///
/// Posée sur chaque route mobile par le routeur (`cibles/routeur.dart`) ; le back-office web et la coquille de gestion (dont
/// la `NavigationBar` gère elle-même la barre système) ne l'utilisent pas.
class ZoneBarreSysteme extends StatelessWidget {
  const ZoneBarreSysteme({super.key, required this.child});

  final Widget child;

  /// Barre de navigation transparente, icônes lisibles sur le fond du thème (sombres en clair, claires en sombre).
  static SystemUiOverlayStyle styleBarreNavigation(Brightness luminosite) => SystemUiOverlayStyle(
        systemNavigationBarColor: Colors.transparent,
        systemNavigationBarDividerColor: Colors.transparent,
        systemNavigationBarIconBrightness: luminosite == Brightness.dark ? Brightness.light : Brightness.dark,
        systemNavigationBarContrastEnforced: false,
      );

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: styleBarreNavigation(theme.brightness),
      child: ColoredBox(
        key: const Key('zone-barre-systeme'),
        color: theme.scaffoldBackgroundColor,
        child: SafeArea(top: false, child: child),
      ),
    );
  }
}
