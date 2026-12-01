import 'package:flutter/material.dart';

import '../utils/texte.dart';
import 'ui_premium.dart';

/// Liste déroulante premium d'un formulaire : même matière que les champs ([decorationChampPremium]), menu en carte
/// arrondie, recherche pendant la frappe (sans tenir compte de la casse ni des accents), choix courant coché.
/// Taper exactement une option la choisit ; un texte qui n'en est pas une laisse le champ vide (et invalide).
class ListeDeroulantePremium extends FormField<String> {
  ListeDeroulantePremium({
    super.key,
    required List<String> options,
    required String libelle,
    String? valeur,
    String? indication,
    IconData? icone,
    bool actif = true,
    String? messageManquant,
    ValueChanged<String?>? onChanged,
    double hauteurMenu = 320,
  }) : super(
          initialValue: valeur,
          enabled: actif,
          validator: (v) => v == null ? messageManquant : null,
          builder: (etat) => _ChampDeroulant(
            etat: etat,
            options: options,
            libelle: libelle,
            indication: indication,
            icone: icone,
            actif: actif,
            onChanged: onChanged,
            hauteurMenu: hauteurMenu,
          ),
        );
}

class _ChampDeroulant extends StatefulWidget {
  const _ChampDeroulant({
    required this.etat,
    required this.options,
    required this.libelle,
    required this.indication,
    required this.icone,
    required this.actif,
    required this.onChanged,
    required this.hauteurMenu,
  });

  final FormFieldState<String> etat;
  final List<String> options;
  final String libelle;
  final String? indication;
  final IconData? icone;
  final bool actif;
  final ValueChanged<String?>? onChanged;
  final double hauteurMenu;

  @override
  State<_ChampDeroulant> createState() => _ChampDeroulantState();
}

class _ChampDeroulantState extends State<_ChampDeroulant> {
  late final _texte = TextEditingController(text: widget.etat.value ?? '');

  @override
  void initState() {
    super.initState();
    _texte.addListener(_saisie);
  }

  @override
  void dispose() {
    _texte.dispose();
    super.dispose();
  }

  String? _option(String texte) {
    final cle = sansAccents(texte.trim());
    if (cle.isEmpty) return null;
    for (final o in widget.options) {
      if (sansAccents(o) == cle) return o;
    }
    return null;
  }

  /// Le texte tapé fait la valeur : une option exacte la choisit, sinon le champ se vide.
  void _saisie() {
    final choisie = _option(_texte.text);
    if (choisie != widget.etat.value) _choisir(choisie);
  }

  void _choisir(String? v) {
    widget.etat.didChange(v);
    widget.onChanged?.call(v);
  }

  List<DropdownMenuEntry<String>> _filtrer(List<DropdownMenuEntry<String>> entrees, String filtre) {
    final cle = sansAccents(filtre.trim());
    // Menu ouvert sur le choix courant : toutes les options restent visibles.
    if (cle.isEmpty || filtre == widget.etat.value) return entrees;
    final debut = entrees.where((e) => sansAccents(e.label).startsWith(cle));
    final dedans = entrees.where((e) => !sansAccents(e.label).startsWith(cle) && sansAccents(e.label).contains(cle));
    final resultat = [...debut, ...dedans];
    return resultat.isEmpty
        ? [const DropdownMenuEntry(value: '', label: 'Aucun résultat', enabled: false)]
        : resultat;
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final valeur = widget.etat.value;
    return DropdownMenu<String>(
      controller: _texte,
      enabled: widget.actif,
      initialSelection: valeur,
      expandedInsets: EdgeInsets.zero,
      menuHeight: widget.hauteurMenu,
      enableFilter: true,
      enableSearch: false,
      requestFocusOnTap: true,
      filterCallback: _filtrer,
      textStyle: theme.textTheme.bodyLarge?.copyWith(fontWeight: FontWeight.w600),
      decorationBuilder: (context, menu) => decorationChampPremium(
        context,
        hint: widget.indication,
        icone: widget.icone,
        erreur: widget.etat.errorText,
        suffixe: IconButton(
          tooltip: menu.isOpen ? 'Fermer' : 'Ouvrir la liste',
          onPressed: widget.actif ? () => menu.isOpen ? menu.close() : menu.open() : null,
          icon: AnimatedRotation(
            turns: menu.isOpen ? 0.5 : 0,
            duration: const Duration(milliseconds: 180),
            child: const Icon(Icons.expand_more_rounded),
          ),
        ),
      ).copyWith(labelText: widget.libelle),
      menuStyle: MenuStyle(
        backgroundColor: WidgetStatePropertyAll(scheme.surfaceContainerLowest),
        surfaceTintColor: const WidgetStatePropertyAll(Colors.transparent),
        elevation: const WidgetStatePropertyAll(8),
        shadowColor: WidgetStatePropertyAll(Colors.black.withValues(alpha: 0.25)),
        padding: const WidgetStatePropertyAll(EdgeInsets.symmetric(vertical: 6, horizontal: 6)),
        shape: WidgetStatePropertyAll(RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(rayonChampPremium),
          side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5)),
        )),
      ),
      onSelected: (v) {
        if (v == null || v.isEmpty) return;
        if (v != valeur) _choisir(v);
      },
      dropdownMenuEntries: [
        for (final o in widget.options)
          DropdownMenuEntry(
            value: o,
            label: o,
            trailingIcon: o == valeur ? Icon(Icons.check_rounded, size: 20, color: scheme.primary) : null,
            style: ButtonStyle(
              padding: const WidgetStatePropertyAll(EdgeInsets.symmetric(horizontal: 18)),
              minimumSize: const WidgetStatePropertyAll(Size.fromHeight(46)),
              backgroundColor: WidgetStatePropertyAll(o == valeur ? scheme.primaryContainer.withValues(alpha: 0.6) : null),
              textStyle: WidgetStatePropertyAll(theme.textTheme.bodyLarge?.copyWith(
                fontWeight: o == valeur ? FontWeight.w700 : FontWeight.w500,
              )),
              shape: WidgetStatePropertyAll(RoundedRectangleBorder(borderRadius: BorderRadius.circular(10))),
            ),
          ),
      ],
    );
  }
}
