import 'package:flutter/material.dart';

import 'tuile_raccourci.dart';

/// Briques communes des écrans du chauffeur et du prospecteur, dans la matière des accueils, de Réglages et de la
/// connexion : fond crème, cartes blanches à fin contour, carte vedette au dégradé jaune Yango, pastilles d'icône
/// jaune pâle, accents brun doré. Toutes les teintes viennent du thème (graine jaune Yango).

const double rayonCartePremium = 20;
const double rayonVedette = 24;
const double rayonChampPremium = 16;

/// Titre de section en petites capitales espacées (« MOYENS DE PAIEMENT »…).
class TitreSection extends StatelessWidget {
  const TitreSection(this.texte, {super.key});

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 0, 4, 10),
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

/// Carte blanche à fin contour.
class CartePremium extends StatelessWidget {
  const CartePremium({super.key, required this.child, this.padding = const EdgeInsets.all(16), this.onTap});

  final Widget child;
  final EdgeInsetsGeometry padding;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Material(
      color: scheme.surfaceContainerLowest,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(rayonCartePremium),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.45)),
      ),
      clipBehavior: Clip.antiAlias,
      child: onTap == null
          ? Padding(padding: padding, child: child)
          : InkWell(
              onTap: onTap,
              splashColor: scheme.primaryContainer.withValues(alpha: 0.5),
              highlightColor: scheme.primaryContainer.withValues(alpha: 0.25),
              child: Padding(padding: padding, child: child),
            ),
    );
  }
}

/// Carte vedette : dégradé jaune Yango doux, pour le chiffre principal d'un écran.
class CarteVedette extends StatelessWidget {
  const CarteVedette({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(rayonVedette),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [scheme.primaryContainer, Color.lerp(scheme.primaryContainer, scheme.surfaceContainerLowest, 0.45)!],
        ),
        border: Border.all(color: scheme.primary.withValues(alpha: 0.12)),
        boxShadow: [
          BoxShadow(color: scheme.primary.withValues(alpha: 0.08), blurRadius: 20, offset: const Offset(0, 6)),
        ],
      ),
      child: child,
    );
  }
}

/// Libellé et grand montant d'une carte vedette (« Crédit disponible » / « 6 000 FCFA »).
class ChiffreVedette extends StatelessWidget {
  const ChiffreVedette({super.key, required this.libelle, required this.valeur, this.cleValeur, this.detail});

  final String libelle;
  final String valeur;
  final Key? cleValeur;
  final String? detail;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final encre = theme.colorScheme.onPrimaryContainer;
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(libelle, style: theme.textTheme.labelLarge?.copyWith(color: encre)),
      const SizedBox(height: 2),
      Text(
        valeur,
        key: cleValeur,
        style: theme.textTheme.headlineLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -1, color: encre),
      ),
      if (detail != null) ...[
        const SizedBox(height: 4),
        Text(detail!, style: theme.textTheme.bodySmall?.copyWith(color: encre.withValues(alpha: 0.85))),
      ],
    ]);
  }
}

/// Jauge arrondie (crédit utilisé, progression d'un défi…).
class JaugePremium extends StatelessWidget {
  const JaugePremium({super.key, required this.valeur, this.hauteur = 8, this.surVedette = false, this.atteinte = false});

  final double valeur;
  final double hauteur;

  /// Sur la carte vedette, le fond de jauge est blanc translucide plutôt que crème.
  final bool surVedette;

  /// Objectif atteint : la jauge passe au vert.
  final bool atteinte;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return ClipRRect(
      borderRadius: BorderRadius.circular(hauteur),
      child: LinearProgressIndicator(
        value: valeur.clamp(0, 1).toDouble(),
        minHeight: hauteur,
        color: atteinte ? Colors.green.shade600 : scheme.primary,
        backgroundColor:
            surVedette ? scheme.surfaceContainerLowest.withValues(alpha: 0.7) : scheme.surfaceContainerHigh,
      ),
    );
  }
}

/// Style du bouton principal : pleine largeur, 56 de haut, coins arrondis. À poser sur un [FilledButton] pour
/// garder sa clé sur le bouton lui-même.
ButtonStyle styleBoutonPrincipal({double hauteur = 56}) => FilledButton.styleFrom(
      minimumSize: Size.fromHeight(hauteur),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonChampPremium)),
      textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700, letterSpacing: 0.2),
    );

/// Contenu d'un bouton principal : libellé (et icône), ou indicateur pendant l'envoi.
Widget contenuBouton(BuildContext context, String libelle, {IconData? icone, bool occupe = false}) {
  if (occupe) {
    return SizedBox.square(
      dimension: 22,
      child: CircularProgressIndicator(strokeWidth: 2.4, color: Theme.of(context).colorScheme.onPrimary),
    );
  }
  return Row(mainAxisSize: MainAxisSize.min, children: [
    if (icone != null) ...[Icon(icone, size: 20), const SizedBox(width: 8)],
    Flexible(child: Text(libelle, overflow: TextOverflow.ellipsis)),
  ]);
}

/// Pastille d'icône : carré arrondi jaune pâle ; grise si [attenue].
class PastilleIcone extends StatelessWidget {
  const PastilleIcone(this.icone, {super.key, this.attenue = false, this.taille = 40});

  final IconData icone;
  final bool attenue;
  final double taille;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      width: taille,
      height: taille,
      decoration: BoxDecoration(
        color: attenue ? scheme.surfaceContainerHigh : scheme.primaryContainer,
        borderRadius: BorderRadius.circular(taille * 0.3),
      ),
      child: Icon(
        icone,
        size: taille * 0.52,
        color: attenue ? scheme.onSurface.withValues(alpha: 0.38) : scheme.onPrimaryContainer,
      ),
    );
  }
}

/// Ligne d'une liste en carte : pastille, titre, sous-titre et élément de droite.
class LignePremium extends StatelessWidget {
  const LignePremium({
    super.key,
    required this.icone,
    required this.titre,
    this.sousTitre,
    this.trailing,
    this.badge,
    this.onTap,
    this.attenue = false,
    this.sousTitreLignes = 2,
  });

  final IconData icone;
  final String titre;
  final String? sousTitre;
  final Widget? trailing;

  /// Pastille posée à côté du titre (état) : la description garde toute la largeur.
  final Widget? badge;
  final VoidCallback? onTap;
  final bool attenue;
  final int sousTitreLignes;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final contenu = Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
      child: Row(children: [
        PastilleIcone(icone, attenue: attenue),
        const SizedBox(width: 14),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
            Row(children: [
              Flexible(
                child: Text(
                  titre,
                  style: theme.textTheme.titleSmall?.copyWith(
                    fontSize: 15,
                    fontWeight: FontWeight.w700,
                    color: attenue ? scheme.onSurface.withValues(alpha: 0.45) : scheme.onSurface,
                  ),
                ),
              ),
              if (badge != null) ...[const SizedBox(width: 8), badge!],
            ]),
            if (sousTitre != null && sousTitre!.isNotEmpty) ...[
              const SizedBox(height: 2),
              Text(
                sousTitre!,
                maxLines: sousTitreLignes,
                overflow: TextOverflow.ellipsis,
                style: theme.textTheme.bodySmall?.copyWith(height: 1.35, color: scheme.onSurfaceVariant),
              ),
            ],
          ]),
        ),
        if (trailing != null) ...[const SizedBox(width: 8), trailing!],
      ]),
    );
    if (onTap == null) return contenu;
    return InkWell(onTap: onTap, child: contenu);
  }
}

/// Carte regroupant des [LignePremium], séparées par un filet qui démarre sous le libellé.
class CarteListe extends StatelessWidget {
  const CarteListe({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return CartePremium(
      padding: EdgeInsets.zero,
      child: Column(children: [
        for (var i = 0; i < children.length; i++) ...[
          if (i > 0)
            Divider(height: 1, thickness: 1, indent: 70, endIndent: 16, color: scheme.outlineVariant.withValues(alpha: 0.5)),
          children[i],
        ],
      ]),
    );
  }
}

/// Pastille de statut arrondie : texte foncé sur fond pâle de la même teinte.
class PastilleStatutPremium extends StatelessWidget {
  const PastilleStatutPremium({super.key, required this.texte, required this.couleur});

  final String texte;
  final MaterialColor couleur;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        decoration: BoxDecoration(
          color: couleur.shade50,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: couleur.shade200),
        ),
        child: Text(texte, style: TextStyle(color: couleur.shade900, fontSize: 12, fontWeight: FontWeight.w600)),
      );
}

/// État vide d'une section : une invitation discrète plutôt qu'une ligne nue.
class EtatVide extends StatelessWidget {
  const EtatVide({super.key, required this.icone, required this.texte});

  final IconData icone;
  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 18),
      decoration: BoxDecoration(color: scheme.surfaceContainerLow, borderRadius: BorderRadius.circular(18)),
      child: Row(children: [
        Icon(icone, color: scheme.onSurfaceVariant),
        const SizedBox(width: 12),
        Expanded(child: Text(texte, style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant))),
      ]),
    );
  }
}

/// Décoration des champs : fond crème léger, coins arrondis, cadre brun doré au focus.
InputDecoration decorationChampPremium(
  BuildContext context, {
  String? hint,
  IconData? icone,
  String? erreur,
  String? aide,
  Widget? suffixe,
  String? suffixeTexte,
}) {
  final scheme = Theme.of(context).colorScheme;
  OutlineInputBorder cadre(Color couleur, [double epaisseur = 1]) => OutlineInputBorder(
        borderRadius: BorderRadius.circular(rayonChampPremium),
        borderSide: BorderSide(color: couleur, width: epaisseur),
      );
  return InputDecoration(
    hintText: hint,
    errorText: erreur,
    helperText: aide,
    errorMaxLines: 3,
    helperMaxLines: 2,
    filled: true,
    fillColor: scheme.surfaceContainerLow,
    prefixIcon: icone == null ? null : Icon(icone, color: scheme.onSurfaceVariant),
    suffixIcon: suffixe,
    suffixText: suffixeTexte,
    contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 18),
    hintStyle: TextStyle(color: scheme.onSurfaceVariant.withValues(alpha: 0.6)),
    border: cadre(Colors.transparent),
    enabledBorder: cadre(scheme.outlineVariant.withValues(alpha: 0.5)),
    focusedBorder: cadre(scheme.primary, 1.6),
    errorBorder: cadre(scheme.error),
    focusedErrorBorder: cadre(scheme.error, 1.6),
  );
}

/// Style commun de toutes les fenêtres, celui de « Plus » : poignée, titre discret, tuiles ([GrilleTuiles]), boutons
/// pleine largeur. Application mobile : toujours une feuille qui monte du bas ; back-office sur ordinateur : une
/// fenêtre centrée.
Future<T?> ouvrirFeuillePremium<T>(
  BuildContext context, {
  required Key cle,
  required String titre,
  required List<Widget> Function(BuildContext feuille) contenu,
}) {
  Widget corps(BuildContext feuille, EdgeInsets marges) => SingleChildScrollView(
        key: cle,
        padding: marges,
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          TitreFeuille(titre),
          ...contenu(feuille),
        ]),
      );
  if (!fenetreEnBas(context)) {
    return showDialog<T>(
      context: context,
      builder: (feuille) => Dialog(
        backgroundColor: Theme.of(feuille).colorScheme.surfaceContainerLow,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonFeuille)),
        clipBehavior: Clip.antiAlias,
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 440),
          child: corps(feuille, const EdgeInsets.fromLTRB(20, 22, 20, 18)),
        ),
      ),
    );
  }
  return montrerFeuilleBas<T>(context, (feuille) => corps(feuille, margesFeuille));
}

const EdgeInsets margesFeuille = EdgeInsets.fromLTRB(16, 0, 16, 20);

/// Feuille nue qui monte du bas : fond crème, poignée, au-dessus du clavier et de la barre système. Passer par
/// [ouvrirFeuillePremium] sauf contenu particulier. [fermerACote] : `false` pour ne pas perdre une saisie en touchant
/// à côté ; glisser la feuille vers le bas la referme toujours.
Future<T?> montrerFeuilleBas<T>(BuildContext context, WidgetBuilder contenu, {bool fermerACote = true}) =>
    showModalBottomSheet<T>(
      context: context,
      isDismissible: fermerACote,
      showDragHandle: true,
      isScrollControlled: true,
      useSafeArea: true,
      backgroundColor: Theme.of(context).colorScheme.surfaceContainerLow,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(rayonFeuille))),
      // Toujours un peu de page visible au-dessus : la toucher referme la feuille.
      constraints: BoxConstraints(maxWidth: 640, maxHeight: MediaQuery.sizeOf(context).height * 0.88),
      builder: (feuille) => Padding(
        padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(feuille).bottom),
        child: SafeArea(child: contenu(feuille)),
      ),
    );

const double rayonFeuille = 28;

/// Les fenêtres montent du bas sur téléphone et tablette, quelle que soit la largeur ou l'orientation, et dans une
/// fenêtre étroite sur ordinateur.
bool fenetreEnBas(BuildContext context) =>
    switch (Theme.of(context).platform) { TargetPlatform.android || TargetPlatform.iOS => true, _ => false } ||
    MediaQuery.sizeOf(context).width < 600;

/// Disposition de « Plus » et des raccourcis de l'accueil : deux tuiles par ligne, de même hauteur. En nombre impair,
/// la première se couche sur toute la largeur ([TuileRaccourci.enLigne]) : pas de case vide.
class GrilleTuiles extends StatelessWidget {
  const GrilleTuiles({super.key, required this.tuiles});

  final List<Widget> tuiles;

  @override
  Widget build(BuildContext context) {
    final debut = tuiles.length.isOdd ? 1 : 0;
    return Column(mainAxisSize: MainAxisSize.min, children: [
      if (debut == 1)
        switch (tuiles.first) {
          final TuileRaccourci tuile => tuile.enLigne(),
          final autre => SizedBox(width: double.infinity, child: autre),
        },
      for (var i = debut; i < tuiles.length; i += 2) ...[
        if (i > 0) const SizedBox(height: 10),
        IntrinsicHeight(
          child: Row(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Expanded(child: tuiles[i]),
            const SizedBox(width: 10),
            Expanded(child: tuiles[i + 1]),
          ]),
        ),
      ],
    ]);
  }
}

/// Titre d'une feuille (« Autres services »).
class TitreFeuille extends StatelessWidget {
  const TitreFeuille(this.texte, {super.key});

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 0, 4, 10),
      child: Text(
        texte,
        style: theme.textTheme.titleSmall
            ?.copyWith(fontWeight: FontWeight.w700, color: theme.colorScheme.onSurfaceVariant),
      ),
    );
  }
}

/// Boutons en pied de feuille : l'action, puis le renoncement en dessous. [danger] : action rouge.
class ActionsFeuille extends StatelessWidget {
  const ActionsFeuille({
    super.key,
    required this.action,
    required this.icone,
    required this.onAction,
    this.renoncer = 'Annuler',
    this.danger = false,
    this.cleAction,
  });

  final String action;
  final IconData icone;
  final VoidCallback onAction;
  final String renoncer;
  final bool danger;
  final Key? cleAction;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      const SizedBox(height: 16),
      FilledButton(
        key: cleAction,
        onPressed: onAction,
        style: danger
            ? styleBoutonPrincipal().copyWith(
                backgroundColor: WidgetStatePropertyAll(scheme.error),
                foregroundColor: WidgetStatePropertyAll(scheme.onError),
              )
            : styleBoutonPrincipal(),
        child: contenuBouton(context, action, icone: icone),
      ),
      const SizedBox(height: 4),
      TextButton(onPressed: () => Navigator.pop(context), child: Text(renoncer)),
    ]);
  }
}

/// Demande de confirmation : la question en titre, ce qu'elle concerne et sa conséquence dans une tuile. Rend `false`
/// si la fenêtre est refermée sans confirmer.
Future<bool> confirmerPremium(
  BuildContext context, {
  Key cle = const Key('feuille-confirmation'),
  required String titre,
  required IconData icone,
  required String sujet,
  required String detail,
  required String action,
  IconData iconeAction = Icons.check_rounded,
  String renoncer = 'Annuler',
  bool danger = false,
  Key? cleAction,
}) async =>
    await ouvrirFeuillePremium<bool>(
      context,
      cle: cle,
      titre: titre,
      contenu: (feuille) => [
        GrilleTuiles(tuiles: [TuileRaccourci(icone: icone, titre: sujet, sousTitre: detail, texteEntier: true)]),
        ActionsFeuille(
          action: action,
          icone: iconeAction,
          renoncer: renoncer,
          danger: danger,
          cleAction: cleAction,
          onAction: () => Navigator.pop(feuille, true),
        ),
      ],
    ) ??
    false;
