import 'package:flutter/material.dart';

/// En-tête des pages mobiles, sur le modèle d'Immobilier Manager : titre centré, bouton retour et actions en
/// pastilles arrondies. Les couleurs viennent du thème de Partenaire (jaune Yango), jamais d'une palette propre.
///
/// S'utilise directement en `appBar:` ([PreferredSizeWidget]).
///
/// ```dart
/// appBar: const AppHeader(title: 'Ma recharge'),
/// appBar: AppHeader(title: '', showBack: false, leading: AppHeaderAction(icon: Icons.menu_rounded, …)),
/// ```
class AppHeader extends StatelessWidget implements PreferredSizeWidget {
  const AppHeader({super.key, required this.title, this.showBack, this.onBack, this.actions = const [], this.leading, this.bottom});

  final String title;

  /// Bouton retour : `null` l'affiche dès que la page peut être refermée (comme [AppBar]).
  final bool? showBack;

  /// Remplace le retour par défaut ([Navigator.maybePop]).
  final VoidCallback? onBack;

  /// Pastille à gauche sur les écrans racines (bouton menu de l'accueil) ; ignorée quand le retour s'affiche.
  final Widget? leading;

  /// Pastilles à droite, espacées de 6.
  final List<Widget> actions;

  /// Contenu sous la barre (onglets).
  final PreferredSizeWidget? bottom;

  static const double _paddingVertical = 12;
  static const double _hauteurContenu = AppHeaderAction.hauteur;

  @override
  Size get preferredSize =>
      Size.fromHeight(_hauteurContenu + _paddingVertical * 2 + (bottom?.preferredSize.height ?? 0));

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final retour = showBack ?? (ModalRoute.of(context)?.canPop ?? false);
    final barre = SizedBox(
      height: _hauteurContenu,
      // Titre centré sur la barre, et non dans la place que lui laissent les boutons : une action large ne le
      // décale pas (mécanique interne d'AppBar).
      child: NavigationToolbar(
        leading: retour
            ? AppHeaderAction(
                key: const Key('entete-retour'),
                icon: Icons.arrow_back_rounded,
                tooltip: MaterialLocalizations.of(context).backButtonTooltip,
                onTap: onBack ?? () => Navigator.of(context).maybePop(),
              )
            : leading,
        middle: title.isEmpty ? null : Text(
          title,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          textAlign: TextAlign.center,
          style: theme.textTheme.titleMedium?.copyWith(
            fontSize: 17,
            fontWeight: FontWeight.w800,
            letterSpacing: -0.3,
            color: theme.colorScheme.onSurface,
          ),
        ),
        trailing: actions.isEmpty
            ? null
            : Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  for (var i = 0; i < actions.length; i++) ...[if (i > 0) const SizedBox(width: 6), actions[i]],
                ],
              ),
        centerMiddle: true,
        middleSpacing: 8,
      ),
    );
    return Material(
      color: theme.scaffoldBackgroundColor,
      child: SafeArea(
        bottom: false,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: _paddingVertical),
              child: barre,
            ),
            ?bottom,
          ],
        ),
      ),
    );
  }
}

/// Pastille d'en-tête : icône, texte ou chargement, même forme que le bouton retour. Utilisable aussi dans les
/// `actions` d'une [AppBar] (back-office).
class AppHeaderAction extends StatelessWidget {
  const AppHeaderAction({
    super.key,
    this.icon,
    this.label,
    this.tooltip,
    this.onTap,
    this.loading = false,
    this.pastille = false,
  }) : assert(icon != null || label != null || loading, 'AppHeaderAction : icône, texte ou chargement');

  static const double hauteur = 38;
  static const double _largeurIcone = 52;

  final IconData? icon;
  final String? label;

  /// Libellé d'accessibilité et info-bulle (obligatoire en pratique pour une icône seule).
  final String? tooltip;
  final VoidCallback? onTap;
  final bool loading;

  /// Petit point de rappel (ex. : notifications non lues).
  final bool pastille;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final actif = onTap != null && !loading;
    final couleur = actif ? scheme.onSurface : scheme.onSurface.withValues(alpha: 0.38);
    final Widget contenu = loading
        ? SizedBox.square(dimension: 16, child: CircularProgressIndicator(strokeWidth: 2, color: scheme.onSurface))
        : label != null
        ? Text(
            label!,
            style: TextStyle(fontSize: 14, fontWeight: FontWeight.w600, color: couleur),
          )
        : Icon(icon, size: 20, color: couleur);
    Widget bouton = Material(
      color: scheme.surfaceContainerHighest,
      shape: const StadiumBorder(),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: actif ? onTap : null,
        child: Container(
          height: hauteur,
          width: label == null ? _largeurIcone : null,
          padding: label == null ? null : const EdgeInsets.symmetric(horizontal: 14),
          alignment: Alignment.center,
          child: contenu,
        ),
      ),
    );
    if (pastille) {
      bouton = Stack(
        clipBehavior: Clip.none,
        children: [
          bouton,
          Positioned(
            top: 6,
            right: 12,
            child: Container(
              width: 8,
              height: 8,
              decoration: BoxDecoration(color: scheme.error, shape: BoxShape.circle),
            ),
          ),
        ],
      );
    }
    return Semantics(
      button: true,
      enabled: actif,
      label: tooltip,
      child: tooltip == null ? bouton : Tooltip(message: tooltip!, child: bouton),
    );
  }
}
