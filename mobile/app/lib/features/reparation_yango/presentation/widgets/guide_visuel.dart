import 'package:flutter/material.dart';

import 'telephone.dart';

/// Un geste du guide : ce qu'il faut faire, et l'écran où le faire.
class Geste {
  const Geste(this.titre, this.ecran, {this.astuce, this.iphone = false, this.raccourci = false});

  final String titre;
  final String? astuce;
  final Widget ecran;
  final bool iphone;

  /// Écran sur lequel arrive le bouton « Ouvrir les réglages ».
  final bool raccourci;
}

/// Gestes à faire défiler, un par image. La consigne est au-dessus du téléphone, toujours à la même place.
class GuideVisuel extends StatefulWidget {
  const GuideVisuel({super.key, required this.gestes, required this.hauteur, this.depart = 0});

  final List<Geste> gestes;

  /// Première image montrée.
  final int depart;

  /// Hauteur du téléphone.
  final double hauteur;

  @override
  State<GuideVisuel> createState() => _GuideVisuelState();
}

class _GuideVisuelState extends State<GuideVisuel> {
  late final _pages = PageController(initialPage: widget.depart);
  late int _rang = widget.depart;

  @override
  void dispose() {
    _pages.dispose();
    super.dispose();
  }

  void _aller(int rang) => _pages.animateToPage(rang, duration: const Duration(milliseconds: 320), curve: Curves.easeOutCubic);

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final gestes = widget.gestes;
    final geste = gestes[_rang];
    return Column(children: [
      Semantics(
        liveRegion: true,
        child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Container(
            width: 34,
            height: 34,
            alignment: Alignment.center,
            decoration: const BoxDecoration(color: Cible.couleur, shape: BoxShape.circle),
            child: Text('${_rang + 1}',
                style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800, color: Colors.white)),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: ConstrainedBox(
              // Deux lignes réservées : le téléphone ne saute pas d'un geste à l'autre.
              constraints: const BoxConstraints(minHeight: 66),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(geste.titre,
                    key: const Key('geste-titre'),
                    style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800, height: 1.25)),
                if (geste.astuce != null) ...[
                  const SizedBox(height: 3),
                  Text(geste.astuce!,
                      style: theme.textTheme.bodySmall?.copyWith(height: 1.35, color: scheme.onSurfaceVariant)),
                ],
              ]),
            ),
          ),
        ]),
      ),
      const SizedBox(height: 10),
      SizedBox(
        height: widget.hauteur + 34,
        child: Stack(alignment: Alignment.center, children: [
          PageView(
            key: const Key('guide-gestes'),
            controller: _pages,
            onPageChanged: (i) => setState(() => _rang = i),
            children: [
              for (var i = 0; i < gestes.length; i++)
                Align(
                  alignment: Alignment.topCenter,
                  child: Telephone(
                    // Le doigt rebat quand l'image arrive à l'écran.
                    key: ValueKey((i, i == _rang)),
                    ecran: gestes[i].ecran,
                    description: 'Image ${i + 1} : ${gestes[i].titre}',
                    hauteur: widget.hauteur,
                    iphone: gestes[i].iphone,
                  ),
                ),
            ],
          ),
          Align(
            alignment: Alignment.centerLeft,
            child: _Fleche(
              key: const Key('geste-precedent'),
              icone: Icons.chevron_left_rounded,
              bulle: 'Image précédente',
              onTap: _rang == 0 ? null : () => _aller(_rang - 1),
            ),
          ),
          Align(
            alignment: Alignment.centerRight,
            child: _Fleche(
              key: const Key('geste-suivant'),
              icone: Icons.chevron_right_rounded,
              bulle: 'Image suivante',
              onTap: _rang == gestes.length - 1 ? null : () => _aller(_rang + 1),
            ),
          ),
        ]),
      ),
      ExcludeSemantics(
        child: Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          for (var i = 0; i < gestes.length; i++)
            AnimatedContainer(
              duration: const Duration(milliseconds: 200),
              width: i == _rang ? 24 : 8,
              height: 8,
              margin: const EdgeInsets.symmetric(horizontal: 3),
              decoration: BoxDecoration(
                color: i == _rang ? Cible.couleur : scheme.outlineVariant,
                borderRadius: BorderRadius.circular(4),
              ),
            ),
        ]),
      ),
    ]);
  }
}

class _Fleche extends StatelessWidget {
  const _Fleche({super.key, required this.icone, required this.bulle, required this.onTap});

  final IconData icone;
  final String bulle;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    // Rien à montrer dans ce sens : pas de bouton mort.
    if (onTap == null) return const SizedBox.square(dimension: 48);
    return IconButton(
      onPressed: onTap,
      tooltip: bulle,
      iconSize: 30,
      style: IconButton.styleFrom(
        fixedSize: const Size.square(48),
        backgroundColor: scheme.surfaceContainerLowest,
        foregroundColor: scheme.onSurface,
        elevation: 3,
        shadowColor: Colors.black45,
      ),
      icon: Icon(icone),
    );
  }
}
