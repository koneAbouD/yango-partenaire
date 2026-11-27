import 'package:flutter/material.dart';

/// Briques de la page Réglages. Toutes les teintes viennent du thème de Partenaire (graine jaune Yango) :
///  - fond de page crème ([ColorScheme.surface]) ;
///  - cartes blanches ([ColorScheme.surfaceContainerLowest]), filet très léger et ombre douce ;
///  - icônes posées sur une pastille jaune pâle ([ColorScheme.primaryContainer]) ;
///  - rouge réservé à la déconnexion.

const double rayonCarteReglages = 20;

/// Décalage du filet : il démarre sous le libellé (marge 16 + pastille 40 + gouttière 14).
const double _retraitFilet = 70;

/// Titre de section au-dessus d'une carte (« SÉCURITÉ »…).
class TitreSectionReglages extends StatelessWidget {
  const TitreSectionReglages(this.texte, {super.key});

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(6, 0, 6, 8),
      child: Text(
        texte.toUpperCase(),
        style: theme.textTheme.labelMedium?.copyWith(
          letterSpacing: 1.1,
          fontWeight: FontWeight.w700,
          color: theme.colorScheme.onSurfaceVariant,
        ),
      ),
    );
  }
}

/// Carte de lignes de réglage séparées par un filet.
class CarteReglages extends StatelessWidget {
  const CarteReglages({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final lignes = <Widget>[];
    for (var i = 0; i < children.length; i++) {
      if (i > 0) {
        lignes.add(
          Divider(
            height: 1,
            thickness: 1,
            indent: _retraitFilet,
            endIndent: 16,
            color: scheme.outlineVariant.withValues(alpha: 0.5),
          ),
        );
      }
      lignes.add(children[i]);
    }
    return DecoratedBox(
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        borderRadius: BorderRadius.circular(rayonCarteReglages),
        border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.45)),
        boxShadow: [
          BoxShadow(color: scheme.shadow.withValues(alpha: 0.035), blurRadius: 14, offset: const Offset(0, 3)),
        ],
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(rayonCarteReglages),
        child: Column(children: lignes),
      ),
    );
  }
}

/// Pastille d'icône : carré arrondi jaune pâle, icône brun doré. [danger] passe aux teintes d'erreur.
class PastilleIconeReglage extends StatelessWidget {
  const PastilleIconeReglage({super.key, required this.icon, this.actif = true, this.danger = false});

  final IconData icon;
  final bool actif;
  final bool danger;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final (fond, encre) = switch ((actif, danger)) {
      (false, _) => (scheme.surfaceContainerHigh, scheme.onSurface.withValues(alpha: 0.38)),
      (true, true) => (scheme.errorContainer, scheme.onErrorContainer),
      (true, false) => (scheme.primaryContainer, scheme.onPrimaryContainer),
    };
    return Container(
      width: 40,
      height: 40,
      decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(12)),
      child: Icon(icon, size: 21, color: encre),
    );
  }
}

/// Ligne de réglage : pastille, libellé, description et élément de droite. Sans [onTap], la ligne est en retrait ;
/// avec [onTap] et sans [trailing], un chevron indique qu'elle ouvre une page. Hauteur minimale de 64 : une cible
/// confortable au pouce.
class TuileReglage extends StatelessWidget {
  const TuileReglage({
    super.key,
    required this.icon,
    required this.title,
    this.description,
    this.onTap,
    this.trailing,
    this.danger = false,
  });

  final IconData icon;
  final String title;
  final String? description;
  final VoidCallback? onTap;
  final Widget? trailing;

  /// Action sensible (rouge).
  final bool danger;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final actif = onTap != null;
    final attenue = scheme.onSurface.withValues(alpha: 0.38);
    final couleurTitre = !actif ? attenue : (danger ? scheme.error : scheme.onSurface);
    final contenu = ConstrainedBox(
      constraints: const BoxConstraints(minHeight: 64),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
        child: Row(
          children: [
            PastilleIconeReglage(icon: icon, actif: actif, danger: danger),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    title,
                    style: theme.textTheme.titleSmall?.copyWith(
                      fontSize: 15,
                      fontWeight: FontWeight.w700,
                      letterSpacing: -0.1,
                      color: couleurTitre,
                    ),
                  ),
                  if (description != null && description!.isNotEmpty) ...[
                    const SizedBox(height: 2),
                    Text(
                      description!,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.bodySmall?.copyWith(height: 1.3, color: scheme.onSurfaceVariant),
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(width: 8),
            if (trailing != null)
              trailing!
            else if (actif)
              Icon(Icons.chevron_right_rounded, size: 22, color: scheme.onSurfaceVariant.withValues(alpha: 0.7)),
          ],
        ),
      ),
    );
    if (!actif) return contenu;
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        splashColor: scheme.primaryContainer.withValues(alpha: 0.5),
        highlightColor: scheme.primaryContainer.withValues(alpha: 0.25),
        child: contenu,
      ),
    );
  }
}

/// Interrupteur réduit à l'échelle de la ligne ; la ligne entière reste cliquable.
class InterrupteurReglage extends StatelessWidget {
  const InterrupteurReglage({super.key, required this.value, this.onChanged});

  final bool value;
  final ValueChanged<bool>? onChanged;

  @override
  Widget build(BuildContext context) => Transform.scale(
    scale: 0.85,
    child: Switch(value: value, onChanged: onChanged, materialTapTargetSize: MaterialTapTargetSize.shrinkWrap),
  );
}
