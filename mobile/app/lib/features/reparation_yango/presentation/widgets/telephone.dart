import 'package:flutter/material.dart';

/// Téléphone dessiné autour d'un écran de 360 × 660 points. Tout est vectoriel : net à toute taille, sans image à
/// télécharger. L'écran est une illustration : taille de texte fixe, description unique pour les lecteurs d'écran.
class Telephone extends StatelessWidget {
  const Telephone({super.key, required this.ecran, required this.description, required this.hauteur, this.iphone = false});

  final Widget ecran;
  final String description;
  final double hauteur;
  final bool iphone;

  static const _ecran = Size(360, 660);
  static const _bord = 11.0;

  /// Largeur occupée pour une hauteur donnée.
  static double largeurPour(double hauteur) => hauteur * (_ecran.width + 2 * _bord + 6) / (_ecran.height + 2 * _bord);

  @override
  Widget build(BuildContext context) => Semantics(
        image: true,
        label: description,
        excludeSemantics: true,
        child: SizedBox(
          height: hauteur,
          child: FittedBox(
            child: MediaQuery(
              data: MediaQuery.of(context).copyWith(textScaler: TextScaler.noScaling),
              // Calque des cibles : le cadre et le doigt passent au-dessus de l'écran et peuvent en déborder.
              child: SizedBox(
                width: _ecran.width + 2 * _bord + 6,
                height: _ecran.height + 2 * _bord,
                child: Overlay.wrap(
                  clipBehavior: Clip.none,
                  child: Stack(clipBehavior: Clip.none, children: [
                    // Boutons latéraux.
                    const Positioned(right: 0, top: 150, child: _BoutonLateral(hauteur: 64)),
                    if (iphone) const Positioned(left: 0, top: 130, child: _BoutonLateral(hauteur: 46)),
                    Container(
                      margin: const EdgeInsets.symmetric(horizontal: 3),
                      padding: const EdgeInsets.all(_bord - 1.5),
                      decoration: BoxDecoration(
                        gradient: const LinearGradient(
                          begin: Alignment.topLeft,
                          end: Alignment.bottomRight,
                          colors: [Color(0xFF3A3A3E), Color(0xFF0E0E10), Color(0xFF2B2B2F)],
                        ),
                        borderRadius: BorderRadius.circular(48),
                        border: Border.all(color: const Color(0xFF6C6C72), width: 1.5),
                        boxShadow: const [
                          BoxShadow(color: Color(0x2E000000), blurRadius: 24, offset: Offset(0, 10)),
                          BoxShadow(color: Color(0x1F000000), blurRadius: 8, offset: Offset(0, 3)),
                        ],
                      ),
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(37),
                        child: DefaultTextStyle.merge(
                          style: const TextStyle(
                              fontSize: 15, color: Color(0xFF1B1B21), height: 1.25, letterSpacing: 0),
                          child: ecran,
                        ),
                      ),
                    ),
                  ]),
                ),
              ),
            ),
          ),
        ),
      );
}

class _BoutonLateral extends StatelessWidget {
  const _BoutonLateral({required this.hauteur});

  final double hauteur;

  @override
  Widget build(BuildContext context) => Container(
        width: 6,
        height: hauteur,
        decoration: BoxDecoration(color: const Color(0xFF2B2B2F), borderRadius: BorderRadius.circular(3)),
      );
}

/// Heure, réseau et batterie ; caméra au centre.
class BarreEtat extends StatelessWidget {
  const BarreEtat({super.key, this.couleur = const Color(0xFF1B1B21), this.iphone = false});

  final Color couleur;
  final bool iphone;

  @override
  Widget build(BuildContext context) => SizedBox(
        height: 40,
        child: Stack(alignment: Alignment.center, children: [
          Container(
            width: iphone ? 88 : 13,
            height: iphone ? 25 : 13,
            decoration: BoxDecoration(color: Colors.black, borderRadius: BorderRadius.circular(20)),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 26),
            child: Row(children: [
              Text('9:41', style: TextStyle(fontSize: 14, fontWeight: FontWeight.w600, color: couleur)),
              const Spacer(),
              Icon(Icons.signal_cellular_alt_rounded, size: 16, color: couleur),
              const SizedBox(width: 4),
              Icon(Icons.wifi_rounded, size: 16, color: couleur),
              const SizedBox(width: 4),
              RotatedBox(quarterTurns: 1, child: Icon(Icons.battery_5_bar_rounded, size: 18, color: couleur)),
            ]),
          ),
        ]),
      );
}

/// Trait de navigation en bas de l'écran.
class BarreGestes extends StatelessWidget {
  const BarreGestes({super.key, this.couleur = const Color(0xFF55555C)});

  final Color couleur;

  @override
  Widget build(BuildContext context) => SizedBox(
        height: 20,
        child: Center(
          child: Container(
            width: 108,
            height: 4,
            decoration: BoxDecoration(color: couleur, borderRadius: BorderRadius.circular(2)),
          ),
        ),
      );
}

/// Icône de Yango Pro : la vraie, lue sur le téléphone, sinon un dessin neutre (jamais une copie du logo).
class IconeYango extends InheritedWidget {
  const IconeYango({super.key, required this.image, required super.child});

  final ImageProvider? image;

  static Widget dessiner(BuildContext context, double taille, {double rayon = 0.5}) {
    final image = context.dependOnInheritedWidgetOfExactType<IconeYango>()?.image;
    return ClipRRect(
      borderRadius: BorderRadius.circular(taille * rayon),
      child: SizedBox.square(
        dimension: taille,
        child: image != null
            ? Image(image: image, fit: BoxFit.cover, gaplessPlayback: true)
            : ColoredBox(
                color: const Color(0xFF1C1C1E),
                child: Icon(Icons.local_taxi_rounded, size: taille * 0.58, color: Colors.white),
              ),
      ),
    );
  }

  @override
  bool updateShouldNotify(IconeYango ancien) => ancien.image != image;
}

/// Zone à toucher : cadre orange et doigt, qui battent quelques secondes puis restent affichés.
class Cible extends StatefulWidget {
  const Cible({
    super.key,
    required this.child,
    this.rayon = 24,
    this.marge = 5,
    this.doigt = const Alignment(0.75, 1),
    this.glisser = 0,
  });

  final Widget child;
  final double rayon;

  /// Écart entre l'élément et le cadre ; négatif pour rester à l'intérieur.
  final double marge;

  /// Où pointe le bout du doigt, dans l'élément.
  final Alignment doigt;

  /// Le doigt glisse vers le haut de cette distance au lieu d'appuyer ; pas de cadre.
  final double glisser;

  static const couleur = Color(0xFFFF6D00);

  @override
  State<Cible> createState() => _CibleState();
}

class _CibleState extends State<Cible> with SingleTickerProviderStateMixin {
  final _calque = OverlayPortalController()..show();
  late final _battement = AnimationController(vsync: this, duration: const Duration(milliseconds: 1300));

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    // Fini, et non infini : la batterie du chauffeur, et une image fixe reste lisible.
    if (!MediaQuery.disableAnimationsOf(context) && !_battement.isAnimating && _battement.value == 0) {
      _battement.repeat(count: 5);
    }
  }

  @override
  void dispose() {
    _battement.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => OverlayPortal.overlayChildLayoutBuilder(
        controller: _calque,
        overlayChildBuilder: (_, place) {
          final origine = MatrixUtils.transformPoint(place.childPaintTransform, Offset.zero);
          final zone = (origine & place.childSize).inflate(widget.marge);
          final bout = widget.doigt.withinRect(origine & place.childSize);
          return IgnorePointer(
            child: AnimatedBuilder(
              animation: _battement,
              builder: (_, _) {
                final anime = _battement.isAnimating;
                final t = anime ? _battement.value : 0.0;
                // Le doigt descend, appuie, remonte ; au repos, il est posé.
                final leve = anime && widget.glisser == 0 ? (2 * t - 1).abs() : 0.0;
                final glisse = widget.glisser * Curves.easeInOut.transform(t);
                return Stack(clipBehavior: Clip.none, children: [
                  if (widget.glisser == 0) Positioned.fromRect(rect: zone, child: _cadre(t)),
                  Positioned(
                    left: bout.dx - _Doigt.bout.dx + 10 * leve,
                    top: bout.dy - _Doigt.bout.dy + 14 * leve - glisse,
                    child: const _Doigt(),
                  ),
                ]);
              },
            ),
          );
        },
        child: widget.child,
      );

  /// Cadre, et onde qui s'en écarte à chaque battement.
  Widget _cadre(double t) => DecoratedBox(
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(widget.rayon),
          border: Border.all(
            color: Cible.couleur.withValues(alpha: 0.38 * (1 - t)),
            width: 4 + 12 * t,
            strokeAlign: BorderSide.strokeAlignOutside,
          ),
        ),
        child: DecoratedBox(
          decoration: BoxDecoration(
            color: Cible.couleur.withValues(alpha: 0.07),
            borderRadius: BorderRadius.circular(widget.rayon),
            border: Border.all(color: Cible.couleur, width: 3.5),
          ),
        ),
      );
}

class _Doigt extends StatelessWidget {
  const _Doigt();

  /// Bout de l'index dans le dessin.
  static const bout = Offset(30.5, 3);

  @override
  Widget build(BuildContext context) => const SizedBox(
        width: 62,
        height: 70,
        child: CustomPaint(painter: _PeintreDoigt()),
      );
}

/// Main blanche, index tendu, cernée de noir : lisible sur tous les fonds.
class _PeintreDoigt extends CustomPainter {
  const _PeintreDoigt();

  @override
  void paint(Canvas canvas, Size size) {
    final main = Path()
      // Index.
      ..moveTo(24, 38)
      ..lineTo(24, 7)
      ..arcToPoint(const Offset(37, 7), radius: const Radius.circular(6.5))
      ..lineTo(37, 27)
      // Trois doigts repliés.
      ..arcToPoint(const Offset(46, 30), radius: const Radius.circular(5.5))
      ..arcToPoint(const Offset(54, 33), radius: const Radius.circular(5.5))
      ..arcToPoint(const Offset(61, 38), radius: const Radius.circular(5))
      ..lineTo(61, 50)
      ..quadraticBezierTo(61, 69, 43, 69)
      ..lineTo(36, 69)
      ..quadraticBezierTo(26, 69, 21, 60)
      // Pouce.
      ..lineTo(10, 44)
      ..arcToPoint(const Offset(18, 36), radius: const Radius.circular(6))
      ..close();
    canvas
      ..drawPath(
          main.shift(const Offset(0, 4)),
          Paint()
            ..color = const Color(0x55000000)
            ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 5))
      ..drawPath(main, Paint()..color = Colors.white)
      ..drawPath(
          main,
          Paint()
            ..color = const Color(0xFF1B1B21)
            ..style = PaintingStyle.stroke
            ..strokeJoin = StrokeJoin.round
            ..strokeWidth = 2.6);
    final pli = Paint()
      ..color = const Color(0xFF1B1B21)
      ..strokeCap = StrokeCap.round
      ..strokeWidth = 2.2;
    canvas
      ..drawLine(const Offset(37, 27), const Offset(37, 41), pli)
      ..drawLine(const Offset(46, 31), const Offset(46, 42), pli)
      ..drawLine(const Offset(54, 34), const Offset(54, 43), pli);
  }

  @override
  bool shouldRepaint(_PeintreDoigt ancien) => false;
}
