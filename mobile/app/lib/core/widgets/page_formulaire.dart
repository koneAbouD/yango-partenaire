import 'package:flutter/material.dart';

/// Formulaire de création ou de modification en pleine page, plutôt qu'en fenêtre : en-tête (retour, pastille,
/// titre), formulaire dans une large carte, actions dans une barre fixée en bas, toujours visibles. Dans le
/// back-office, la page s'ouvre dans la zone de contenu : le menu latéral reste à portée.
class PageFormulaireGestion extends StatelessWidget {
  const PageFormulaireGestion({
    super.key,
    required this.icone,
    required this.titre,
    this.sousTitre,
    required this.child,
    required this.actions,
    this.aide,
    this.occupe = false,
    this.largeur = 820,
  });

  final IconData icone;
  final String titre;
  final String? sousTitre;
  final Widget child;

  /// Boutons de la barre du bas, le principal en dernier.
  final List<Widget> actions;

  /// Rappel discret à gauche de la barre d'actions (grand écran).
  final String? aide;

  /// Envoi en cours : le retour est bloqué.
  final bool occupe;

  /// Largeur maximale du contenu.
  final double largeur;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final etroit = MediaQuery.sizeOf(context).width < 700;
    final marge = etroit ? 16.0 : 28.0;
    Widget borne(Widget enfant) => Center(
          child: ConstrainedBox(constraints: BoxConstraints(maxWidth: largeur), child: enfant),
        );

    final entete = Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
      IconButton.filledTonal(
        key: const Key('retour-formulaire'),
        tooltip: 'Retour',
        onPressed: occupe ? null : () => Navigator.maybePop(context),
        icon: const Icon(Icons.arrow_back_rounded),
      ),
      SizedBox(width: etroit ? 12 : 18),
      if (!etroit) ...[
        Container(
          width: 52,
          height: 52,
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: [scheme.primaryContainer, scheme.primaryContainer.withValues(alpha: 0.55)],
            ),
            borderRadius: BorderRadius.circular(16),
          ),
          child: Icon(icone, color: scheme.onPrimaryContainer, size: 26),
        ),
        const SizedBox(width: 16),
      ],
      Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(titre,
              style: (etroit ? theme.textTheme.titleLarge : theme.textTheme.headlineSmall)
                  ?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.2)),
          if (sousTitre != null)
            Padding(
              padding: const EdgeInsets.only(top: 3),
              child: Text(sousTitre!, style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
            ),
        ]),
      ),
    ]);

    final carte = Container(
      padding: EdgeInsets.fromLTRB(etroit ? 18 : 32, etroit ? 8 : 14, etroit ? 18 : 32, etroit ? 20 : 30),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        borderRadius: BorderRadius.circular(24),
        border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.45)),
        boxShadow: [
          BoxShadow(color: Colors.black.withValues(alpha: 0.04), blurRadius: 24, offset: const Offset(0, 8)),
        ],
      ),
      child: child,
    );

    final barre = DecoratedBox(
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        border: Border(top: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5))),
        boxShadow: [
          BoxShadow(color: Colors.black.withValues(alpha: 0.05), blurRadius: 16, offset: const Offset(0, -4)),
        ],
      ),
      child: SafeArea(
        top: false,
        child: Padding(
          padding: EdgeInsets.symmetric(horizontal: marge, vertical: 12),
          child: borne(Row(children: [
            if (aide != null && !etroit)
              Expanded(
                child: Row(children: [
                  Icon(Icons.info_outline_rounded, size: 16, color: scheme.onSurfaceVariant),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(aide!,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                  ),
                ]),
              )
            else
              const Spacer(),
            const SizedBox(width: 12),
            Flexible(
              flex: etroit ? 1 : 0,
              child: Wrap(
                alignment: WrapAlignment.end,
                crossAxisAlignment: WrapCrossAlignment.center,
                spacing: 10,
                runSpacing: 8,
                children: actions,
              ),
            ),
          ])),
        ),
      ),
    );

    return PopScope(
      canPop: !occupe,
      child: Scaffold(
        backgroundColor: theme.scaffoldBackgroundColor,
        body: Column(children: [
          Expanded(
            child: SafeArea(
              bottom: false,
              child: SingleChildScrollView(
                padding: EdgeInsets.fromLTRB(marge, etroit ? 12 : 24, marge, 32),
                child: borne(Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  entete,
                  SizedBox(height: etroit ? 16 : 24),
                  carte,
                ])),
              ),
            ),
          ),
          barre,
        ]),
      ),
    );
  }
}

/// Ouvre un formulaire en pleine page (fondu et léger glissé vers le haut) ; renvoie ce que la page dépose en se
/// fermant (`Navigator.pop(context, resultat)`).
Future<T?> ouvrirPageFormulaire<T>(BuildContext context, WidgetBuilder builder) =>
    Navigator.of(context).push<T>(PageRouteBuilder<T>(
      transitionDuration: const Duration(milliseconds: 260),
      reverseTransitionDuration: const Duration(milliseconds: 200),
      pageBuilder: (context, _, _) => builder(context),
      transitionsBuilder: (_, animation, _, enfant) {
        final courbe = CurvedAnimation(parent: animation, curve: Curves.easeOutCubic);
        return FadeTransition(
          opacity: courbe,
          child: SlideTransition(
            position: Tween(begin: const Offset(0, 0.03), end: Offset.zero).animate(courbe),
            child: enfant,
          ),
        );
      },
    ));
