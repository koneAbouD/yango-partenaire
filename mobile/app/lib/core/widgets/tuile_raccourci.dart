import 'package:flutter/material.dart';

import 'ui_premium.dart';

/// Raccourci de l'accueil (grille 2 × 2) : carte blanche, pastille d'icône jaune pâle, titre et sous-titre. Même
/// matière que les cartes de Réglages et de la connexion ; couleurs tirées du thème (graine jaune Yango).
class TuileRaccourci extends StatelessWidget {
  const TuileRaccourci({
    super.key,
    required this.icone,
    required this.titre,
    this.sousTitre,
    this.action,
    this.badge,
    this.attenue = false,
    this.onTap,
    this.cleBouton,
    this.pied,
    this.texteEntier = false,
  });

  final IconData icone;
  final String titre;
  final String? sousTitre;

  /// Mention de l'action en bas de tuile (« Changer de véhicule »), en brun doré avec une flèche.
  final String? action;

  /// Bulle d'état en haut à droite (« Bientôt »), comme sur les lignes de `LignePremium`.
  final Widget? badge;

  /// Fonction pas encore ouverte : icône et titre grisés.
  final bool attenue;
  final VoidCallback? onTap;

  /// Clé posée sur la zone cliquable (tests), distincte de celle de la carte.
  final Key? cleBouton;

  /// Élément posé sous les textes, sur la largeur de la tuile (plaque d'immatriculation).
  final Widget? pied;

  /// Dans une fenêtre : titre et sous-titre se lisent en entier, sur plusieurs lignes si besoin.
  final bool texteEntier;

  /// Même bouton, couché sur toute la largeur : pastille à gauche, textes, puis chevron s'il se touche.
  Widget enLigne() => CartePremium(
        key: key,
        padding: EdgeInsets.zero,
        child: LignePremium(
          key: cleBouton,
          icone: icone,
          titre: titre,
          sousTitre: sousTitre,
          sousTitreLignes: texteEntier ? 8 : 2,
          badge: badge,
          attenue: attenue,
          trailing: pied ?? (onTap == null ? null : const Icon(Icons.chevron_right_rounded)),
          onTap: onTap,
        ),
      );

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Material(
      color: scheme.surfaceContainerLowest,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.45)),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        key: cleBouton,
        onTap: onTap,
        splashColor: scheme.primaryContainer.withValues(alpha: 0.5),
        highlightColor: scheme.primaryContainer.withValues(alpha: 0.25),
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Container(
                width: 38,
                height: 38,
                decoration: BoxDecoration(
                  color: attenue ? scheme.surfaceContainerHigh : scheme.primaryContainer,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Icon(
                  icone,
                  size: 20,
                  color: attenue ? scheme.onSurface.withValues(alpha: 0.38) : scheme.onPrimaryContainer,
                ),
              ),
              if (badge != null) ...[
                const SizedBox(width: 8),
                Expanded(child: Align(alignment: Alignment.topRight, child: badge)),
              ],
            ]),
            const SizedBox(height: 12),
            Text(
              titre,
              maxLines: texteEntier ? null : 1,
              overflow: texteEntier ? null : TextOverflow.ellipsis,
              style: theme.textTheme.titleSmall?.copyWith(
                fontWeight: FontWeight.w700,
                color: attenue ? scheme.onSurface.withValues(alpha: 0.45) : scheme.onSurface,
              ),
            ),
            if (sousTitre != null) ...[
              const SizedBox(height: 2),
              Text(
                sousTitre!,
                maxLines: texteEntier ? null : 1,
                overflow: texteEntier ? null : TextOverflow.ellipsis,
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant),
              ),
            ],
            if (pied != null) ...[const SizedBox(height: 10), pied!],
            if (action != null) ...[
              const SizedBox(height: 8),
              Row(children: [
                Flexible(
                  child: Text(
                    action!,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.labelMedium?.copyWith(fontWeight: FontWeight.w700, color: scheme.primary),
                  ),
                ),
                const SizedBox(width: 2),
                Icon(Icons.arrow_forward_rounded, size: 14, color: scheme.primary),
              ]),
            ],
          ]),
        ),
      ),
    );
  }
}
