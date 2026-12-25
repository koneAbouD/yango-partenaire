import 'package:flutter/cupertino.dart';
import 'package:flutter/material.dart';

import 'ui_premium.dart';

/// Sélecteur de date à l'image de VTC Manager (`SingleDatePickerDialog`) : feuille ancrée en bas, poignée, molette
/// jour / mois / année, sans boutons. La date affichée est retenue à la fermeture : toucher la poignée, glisser la
/// feuille vers le bas, toucher en dehors ou revenir en arrière.
///
/// Renvoie la date choisie (sans heure), ou `null` si la feuille n'a pas pu s'ouvrir.
Future<DateTime?> choisirDate(
  BuildContext context, {
  required DateTime initiale,
  DateTime? premiere,
  DateTime? derniere,
  String? titre,
}) {
  FocusScope.of(context).unfocus();
  return showDialog<DateTime>(
    context: context,
    barrierColor: Colors.black54,
    builder: (_) => SelecteurDate(initiale: initiale, premiere: premiere, derniere: derniere, titre: titre),
  );
}

class SelecteurDate extends StatefulWidget {
  const SelecteurDate({super.key, required this.initiale, this.premiere, this.derniere, this.titre});

  final DateTime initiale;
  final DateTime? premiere;
  final DateTime? derniere;

  /// Rappel discret de la date en cours de choix (« Délivré le »).
  final String? titre;

  @override
  State<SelecteurDate> createState() => _SelecteurDateState();
}

class _SelecteurDateState extends State<SelecteurDate> {
  late DateTime _choisie;

  // Bornes ramenées au jour : la molette refuse une date initiale hors bornes à la minute près.
  static DateTime _jour(DateTime d) => DateTime(d.year, d.month, d.day);

  DateTime get _premiere => _jour(widget.premiere ?? DateTime(1900));
  DateTime get _derniere => _jour(widget.derniere ?? DateTime(2100));

  @override
  void initState() {
    super.initState();
    var d = _jour(widget.initiale);
    if (d.isBefore(_premiere)) d = _premiere;
    if (d.isAfter(_derniere)) d = _derniere;
    _choisie = d;
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return PopScope<DateTime?>(
      canPop: false,
      onPopInvokedWithResult: (aQuitte, _) {
        if (!aQuitte) Navigator.pop(context, _choisie);
      },
      child: _FeuilleMolette(
        entete: widget.titre == null
            ? null
            : Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16),
                child: Align(alignment: Alignment.centerLeft, child: TitreFeuille(widget.titre!)),
              ),
        child: CupertinoTheme(
          data: CupertinoThemeData(
            brightness: Theme.of(context).brightness,
            primaryColor: scheme.primary,
            textTheme: CupertinoTextThemeData(
              dateTimePickerTextStyle: TextStyle(fontSize: 20, color: scheme.onSurface),
            ),
          ),
          child: CupertinoDatePicker(
            key: const Key('molette-date'),
            mode: CupertinoDatePickerMode.date,
            initialDateTime: _choisie,
            minimumDate: _premiere,
            maximumDate: _derniere,
            dateOrder: DatePickerDateOrder.dmy,
            onDateTimeChanged: (d) => _choisie = _jour(d),
          ),
        ),
      ),
    );
  }
}

/// Feuille ancrée en bas : poignée, en-tête éventuel, molette. Elle se referme en touchant la poignée, en la
/// glissant vers le bas ou en touchant en dehors ; la molette garde pour elle le glisser vertical.
class _FeuilleMolette extends StatefulWidget {
  const _FeuilleMolette({required this.child, this.entete});

  final Widget child;
  final Widget? entete;

  @override
  State<_FeuilleMolette> createState() => _FeuilleMoletteState();
}

class _FeuilleMoletteState extends State<_FeuilleMolette> {
  double _glisse = 0;

  void _glisser(DragUpdateDetails d) => setState(() => _glisse = (_glisse + d.delta.dy).clamp(0.0, 500.0));

  void _lacher(DragEndDetails d) {
    if (_glisse > 90 || d.velocity.pixelsPerSecond.dy > 700) {
      Navigator.maybePop(context);
    } else {
      setState(() => _glisse = 0);
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final basSur = MediaQuery.paddingOf(context).bottom;
    Widget prise(Widget enfant, {Key? cle}) => GestureDetector(
      key: cle,
      behavior: HitTestBehavior.opaque,
      onTap: () => Navigator.maybePop(context),
      onVerticalDragUpdate: _glisser,
      onVerticalDragEnd: _lacher,
      child: enfant,
    );
    return Align(
      alignment: Alignment.bottomCenter,
      child: Transform.translate(
        offset: Offset(0, _glisse),
        child: Material(
          color: Colors.transparent,
          child: ConstrainedBox(
            // Sur le back-office web, la feuille garde une largeur de téléphone.
            constraints: const BoxConstraints(maxWidth: 560),
            child: Container(
              width: double.infinity,
              decoration: BoxDecoration(
                color: scheme.surfaceContainerLow,
                borderRadius: const BorderRadius.vertical(top: Radius.circular(rayonFeuille)),
              ),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  prise(
                    cle: const Key('fermer-selecteur-date'),
                    Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Container(
                          width: double.infinity,
                          alignment: Alignment.center,
                          padding: const EdgeInsets.symmetric(vertical: 22),
                          child: Container(
                            width: 32,
                            height: 4,
                            decoration: BoxDecoration(
                              color: scheme.onSurfaceVariant,
                              borderRadius: BorderRadius.circular(2),
                            ),
                          ),
                        ),
                        ?widget.entete,
                      ],
                    ),
                  ),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    child: CartePremium(padding: EdgeInsets.zero, child: SizedBox(height: 216, child: widget.child)),
                  ),
                  prise(SizedBox(width: double.infinity, height: 20 + basSur)),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
