import 'package:flutter/material.dart';

import 'ui_premium.dart';

/// Briques des pages du back-office, dans la même matière que l'application mobile (cartes blanches à fin contour,
/// pastilles jaune pâle, accents brun doré) mais pensées pour un grand écran : contenu centré, indicateurs en grille,
/// listes en cartes avec survol.

/// Largeur maximale du contenu d'une page de gestion.
const double largeurMaxGestion = 1280;

/// Corps d'une page de gestion : marges, largeur bornée, défilement et rafraîchissement par tirage.
class ContenuGestion extends StatelessWidget {
  const ContenuGestion({super.key, required this.children, this.onRefresh, this.basDePage = 32});

  final List<Widget> children;
  final Future<void> Function()? onRefresh;
  final double basDePage;

  @override
  Widget build(BuildContext context) {
    final etroit = MediaQuery.sizeOf(context).width < 700;
    final liste = ListView(
      padding: EdgeInsets.fromLTRB(etroit ? 16 : 28, etroit ? 12 : 8, etroit ? 16 : 28, basDePage),
      children: [
        Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: largeurMaxGestion),
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: children),
          ),
        ),
      ],
    );
    return onRefresh == null ? liste : RefreshIndicator(onRefresh: onRefresh!, child: liste);
  }
}

/// Indicateur chiffré : pastille d'icône, libellé, valeur, détail facultatif.
class IndicateurGestion extends StatelessWidget {
  const IndicateurGestion({
    super.key,
    required this.icone,
    required this.libelle,
    required this.valeur,
    this.detail,
    this.alerte = false,
    this.cle,
  });

  final IconData icone;
  final String libelle;
  final String valeur;
  final String? detail;

  /// Valeur à surveiller : teinte d'erreur.
  final bool alerte;
  final Key? cle;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return CartePremium(
      padding: const EdgeInsets.all(16),
      child: Row(children: [
        Container(
          width: 44,
          height: 44,
          decoration: BoxDecoration(
            color: alerte ? scheme.errorContainer : scheme.primaryContainer,
            borderRadius: BorderRadius.circular(12),
          ),
          child: Icon(icone, color: alerte ? scheme.onErrorContainer : scheme.onPrimaryContainer),
        ),
        const SizedBox(width: 14),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(libelle,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: theme.textTheme.labelMedium?.copyWith(color: scheme.onSurfaceVariant)),
            const SizedBox(height: 2),
            FittedBox(
              fit: BoxFit.scaleDown,
              alignment: Alignment.centerLeft,
              child: Text(valeur,
                  key: cle,
                  style: theme.textTheme.titleLarge?.copyWith(
                      fontWeight: FontWeight.w800, color: alerte ? scheme.error : scheme.onSurface)),
            ),
            if (detail != null)
              Text(detail!,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
          ]),
        ),
      ]),
    );
  }
}

/// Grille d'indicateurs : autant de colonnes que la largeur le permet (une tuile fait au moins [largeurMin]).
class GrilleIndicateurs extends StatelessWidget {
  const GrilleIndicateurs({super.key, required this.children, this.largeurMin = 220});

  final List<Widget> children;
  final double largeurMin;

  @override
  Widget build(BuildContext context) => LayoutBuilder(builder: (context, contraintes) {
        const espace = 14.0;
        final colonnes = ((contraintes.maxWidth + espace) / (largeurMin + espace)).floor().clamp(1, children.length);
        final largeur = (contraintes.maxWidth - espace * (colonnes - 1)) / colonnes;
        return Wrap(spacing: espace, runSpacing: espace, children: [
          for (final c in children) SizedBox(width: largeur, child: c),
        ]);
      });
}

/// Carte de section : titre, sous-titre et action à droite, puis le contenu.
class CarteGestion extends StatelessWidget {
  const CarteGestion({
    super.key,
    this.titre,
    this.sousTitre,
    this.action,
    required this.child,
    this.padding = const EdgeInsets.fromLTRB(20, 18, 20, 18),
  });

  final String? titre;
  final String? sousTitre;
  final Widget? action;
  final Widget child;
  final EdgeInsetsGeometry padding;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return CartePremium(
      padding: EdgeInsets.zero,
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        if (titre != null || action != null)
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 16, 12, 4),
            child: Row(children: [
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  if (titre != null)
                    Text(titre!, style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
                  if (sousTitre != null)
                    Padding(
                      padding: const EdgeInsets.only(top: 2),
                      child: Text(sousTitre!,
                          style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                    ),
                ]),
              ),
              ?action,
            ]),
          ),
        Padding(padding: padding, child: child),
      ]),
    );
  }
}

/// Liste en carte : lignes séparées par un filet, état vide intégré.
class ListeGestion extends StatelessWidget {
  const ListeGestion({super.key, required this.lignes, required this.vide, this.titre, this.sousTitre, this.action});

  final List<Widget> lignes;
  final String vide;
  final String? titre;
  final String? sousTitre;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return CarteGestion(
      titre: titre,
      sousTitre: sousTitre,
      action: action,
      padding: EdgeInsets.zero,
      child: lignes.isEmpty
          ? Padding(
              padding: const EdgeInsets.symmetric(vertical: 36),
              child: Column(children: [
                Icon(Icons.inbox_outlined, size: 40, color: scheme.outline),
                const SizedBox(height: 10),
                Text(vide, style: TextStyle(color: scheme.onSurfaceVariant, fontWeight: FontWeight.w600)),
              ]),
            )
          : Column(children: [
              for (var i = 0; i < lignes.length; i++) ...[
                if (i > 0) Divider(height: 1, indent: 20, endIndent: 20, color: scheme.outlineVariant.withValues(alpha: 0.5)),
                lignes[i],
              ],
            ]),
    );
  }
}

/// Ligne d'une [ListeGestion] : avatar, titre, détails, métadonnées et actions à droite ; survol et toucher.
class LigneGestion extends StatelessWidget {
  const LigneGestion({
    super.key,
    this.avatar,
    required this.titre,
    this.sousTitre,
    this.badge,
    this.trailing,
    this.onTap,
    this.lignesSousTitre = 2,
    this.choisie = false,
  });

  final Widget? avatar;
  final String titre;
  final String? sousTitre;

  /// Pastille à côté du titre (statut, signal).
  final Widget? badge;
  final Widget? trailing;
  final VoidCallback? onTap;
  final int lignesSousTitre;

  /// Ligne ouverte dans le panneau de détail (vue liste et détail).
  final bool choisie;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final etroit = MediaQuery.sizeOf(context).width < 700;
    final texte = Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
      Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
        Text(titre, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
        ?badge,
      ]),
      if (sousTitre != null && sousTitre!.isNotEmpty)
        Padding(
          padding: const EdgeInsets.only(top: 3),
          child: Text(sousTitre!,
              maxLines: lignesSousTitre,
              overflow: TextOverflow.ellipsis,
              style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.35)),
        ),
    ]);
    return Material(
      color: choisie ? scheme.surfaceContainerHigh : Colors.transparent,
      child: InkWell(
        onTap: onTap,
        hoverColor: scheme.onSurface.withValues(alpha: 0.04),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14),
          child: etroit && trailing != null
              ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  Row(children: [
                    if (avatar != null) ...[avatar!, const SizedBox(width: 12)],
                    Expanded(child: texte),
                    if (onTap != null) Icon(Icons.chevron_right_rounded, color: scheme.outline),
                  ]),
                  const SizedBox(height: 10),
                  Align(alignment: Alignment.centerRight, child: trailing),
                ])
              : Row(children: [
                  if (avatar != null) ...[avatar!, const SizedBox(width: 14)],
                  Expanded(child: texte),
                  if (trailing != null) ...[const SizedBox(width: 12), trailing!],
                  if (onTap != null && trailing == null) Icon(Icons.chevron_right_rounded, color: scheme.outline),
                ]),
        ),
      ),
    );
  }
}

/// Avatar à initiales ; teinte d'alerte possible.
class AvatarInitiales extends StatelessWidget {
  const AvatarInitiales(this.nom, {super.key, this.couleur, this.icone, this.texte});

  final String nom;
  final Color? couleur;
  final IconData? icone;

  /// Remplace les initiales (« 12j »).
  final String? texte;

  static String initiales(String nom) {
    final mots = nom.trim().split(RegExp(r'\s+')).where((m) => m.isNotEmpty).toList();
    if (mots.isEmpty) return '?';
    return (mots.first.characters.first + (mots.length > 1 ? mots.last.characters.first : '')).toUpperCase();
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final fond = couleur ?? scheme.primaryContainer;
    final encre = ThemeData.estimateBrightnessForColor(fond) == Brightness.dark ? Colors.white : scheme.onPrimaryContainer;
    return Container(
      width: 42,
      height: 42,
      alignment: Alignment.center,
      decoration: BoxDecoration(color: fond, shape: BoxShape.circle),
      child: icone != null
          ? Icon(icone, color: encre, size: 22)
          : Text(texte ?? initiales(nom),
              style: TextStyle(fontWeight: FontWeight.w800, fontSize: texte == null ? 15 : 12, color: encre)),
    );
  }
}

/// Filtre en pastilles (onglets) : libellé et compteur facultatif.
class FiltresGestion<T> extends StatelessWidget {
  const FiltresGestion({super.key, required this.options, required this.selection, required this.onChanged});

  final List<(T, String)> options;
  final T selection;
  final ValueChanged<T> onChanged;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Container(
        padding: const EdgeInsets.all(4),
        decoration: BoxDecoration(
          color: scheme.surfaceContainerLowest,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.5)),
        ),
        child: Row(mainAxisSize: MainAxisSize.min, children: [
          for (final (valeur, libelle) in options)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 2),
              child: Material(
                color: valeur == selection ? scheme.primaryContainer : Colors.transparent,
                borderRadius: BorderRadius.circular(10),
                child: InkWell(
                  borderRadius: BorderRadius.circular(10),
                  onTap: () => onChanged(valeur),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 9),
                    child: Text(
                      libelle,
                      style: theme.textTheme.labelLarge?.copyWith(
                        fontWeight: valeur == selection ? FontWeight.w800 : FontWeight.w600,
                        color: valeur == selection ? scheme.onPrimaryContainer : scheme.onSurfaceVariant,
                      ),
                    ),
                  ),
                ),
              ),
            ),
        ]),
      ),
    );
  }
}

/// Bandeau d'information discret (règle de gestion, rappel).
class NoteGestion extends StatelessWidget {
  const NoteGestion(this.texte, {super.key, this.icone = Icons.info_outline_rounded});

  final String texte;
  final IconData icone;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      decoration: BoxDecoration(
        color: scheme.primaryContainer.withValues(alpha: 0.35),
        borderRadius: BorderRadius.circular(14),
      ),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(icone, size: 18, color: scheme.onPrimaryContainer),
        const SizedBox(width: 10),
        Expanded(
          child: Text(texte, style: theme.textTheme.bodySmall?.copyWith(height: 1.4, color: scheme.onPrimaryContainer)),
        ),
      ]),
    );
  }
}

const espaceGestion = SizedBox(height: 18);
