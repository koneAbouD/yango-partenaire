import 'package:flutter/material.dart';

import '../../../../core/widgets/logo_application.dart';

/// Briques des écrans d'authentification, dans la même matière que la page Réglages : fond crème, cartes blanches
/// à ombre douce, accents brun doré. Toutes les teintes viennent du thème de Partenaire (graine jaune Yango).

const double rayonCarteAuth = 24;
const double _rayonChamp = 16;

/// Corps défilant, centré et borné en largeur (tablette, paysage, clavier ouvert).
class CorpsAuth extends StatelessWidget {
  const CorpsAuth({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(20, 24, 20, 24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 440),
              child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: children),
            ),
          ),
        ),
      );
}

/// Logo, titre et sous-titre en tête d'écran.
class EnTeteAuth extends StatelessWidget {
  const EnTeteAuth({super.key, required this.titre, this.sousTitre, this.hauteurLogo = 76});

  final String titre;
  final String? sousTitre;
  final double hauteurLogo;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Column(children: [
      LogoApplication(hauteur: hauteurLogo),
      const SizedBox(height: 18),
      Text(
        titre,
        textAlign: TextAlign.center,
        style: theme.textTheme.headlineSmall?.copyWith(
          fontWeight: FontWeight.w800,
          letterSpacing: -0.5,
          color: scheme.onSurface,
        ),
      ),
      if (sousTitre != null) ...[
        const SizedBox(height: 8),
        Text(
          sousTitre!,
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyMedium?.copyWith(height: 1.4, color: scheme.onSurfaceVariant),
        ),
      ],
    ]);
  }
}

/// Carte blanche qui porte le formulaire.
class CarteAuth extends StatelessWidget {
  const CarteAuth({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.fromLTRB(20, 22, 20, 20),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        borderRadius: BorderRadius.circular(rayonCarteAuth),
        border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.45)),
        boxShadow: [
          BoxShadow(color: scheme.shadow.withValues(alpha: 0.035), blurRadius: 16, offset: const Offset(0, 4)),
        ],
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: children),
    );
  }
}

/// Libellé au-dessus d'un champ (plutôt qu'un libellé flottant : lisible d'un coup d'œil, même rempli).
class LibelleChampAuth extends StatelessWidget {
  const LibelleChampAuth(this.texte, {super.key});

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.only(left: 4, bottom: 8),
      child: Text(
        texte,
        style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w700, color: theme.colorScheme.onSurface),
      ),
    );
  }
}

/// Décoration des champs : fond crème léger, coins arrondis, sans cadre au repos, cadre brun doré au focus.
InputDecoration decorationChampAuth(
  BuildContext context, {
  String? hint,
  IconData? icone,
  String? erreur,
  Widget? suffixe,
}) {
  final scheme = Theme.of(context).colorScheme;
  OutlineInputBorder cadre(Color couleur, [double epaisseur = 1]) => OutlineInputBorder(
        borderRadius: BorderRadius.circular(_rayonChamp),
        borderSide: BorderSide(color: couleur, width: epaisseur),
      );
  return InputDecoration(
    hintText: hint,
    errorText: erreur,
    errorMaxLines: 3,
    filled: true,
    fillColor: scheme.surfaceContainerLow,
    prefixIcon: icone == null ? null : Icon(icone, color: scheme.onSurfaceVariant),
    suffixIcon: suffixe,
    contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 18),
    hintStyle: TextStyle(color: scheme.onSurfaceVariant.withValues(alpha: 0.6)),
    border: cadre(Colors.transparent),
    enabledBorder: cadre(scheme.outlineVariant.withValues(alpha: 0.5)),
    focusedBorder: cadre(scheme.primary, 1.6),
    errorBorder: cadre(scheme.error),
    focusedErrorBorder: cadre(scheme.error, 1.6),
  );
}

/// Bouton principal : pleine largeur, 56 de haut, indicateur pendant l'envoi.
class BoutonAuth extends StatelessWidget {
  const BoutonAuth({super.key, required this.libelle, required this.onPressed, this.occupe = false, this.icone});

  final String libelle;
  final VoidCallback? onPressed;
  final bool occupe;
  final IconData? icone;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return FilledButton(
      onPressed: occupe ? null : onPressed,
      style: FilledButton.styleFrom(
        minimumSize: const Size.fromHeight(56),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(_rayonChamp)),
        textStyle: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700, letterSpacing: 0.2),
        disabledBackgroundColor: scheme.primary.withValues(alpha: 0.6),
        disabledForegroundColor: scheme.onPrimary,
      ),
      child: occupe
          ? SizedBox.square(dimension: 22, child: CircularProgressIndicator(strokeWidth: 2.4, color: scheme.onPrimary))
          : Row(mainAxisSize: MainAxisSize.min, children: [
              Text(libelle),
              if (icone != null) ...[const SizedBox(width: 8), Icon(icone, size: 20)],
            ]),
    );
  }
}

/// Bandeau d'information ou d'erreur (session expirée, compte sans accès…).
class BandeauAuth extends StatelessWidget {
  const BandeauAuth({super.key, required this.message, this.erreur = true});

  final String message;
  final bool erreur;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final (fond, encre) =
        erreur ? (scheme.errorContainer, scheme.onErrorContainer) : (scheme.primaryContainer, scheme.onPrimaryContainer);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(14)),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(erreur ? Icons.error_outline_rounded : Icons.info_outline_rounded, size: 20, color: encre),
        const SizedBox(width: 10),
        Expanded(child: Text(message, style: theme.textTheme.bodyMedium?.copyWith(color: encre, height: 1.35))),
      ]),
    );
  }
}

/// Signature discrète en pied d'écran.
class PiedAuth extends StatelessWidget {
  const PiedAuth({super.key});

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Text(
      'Partenaire Yango · TMK',
      textAlign: TextAlign.center,
      style: theme.textTheme.labelSmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
    );
  }
}
