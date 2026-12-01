import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'gestion_ui.dart';
import 'ui_premium.dart';

export '../utils/texte.dart' show sansAccents;

/// Tableau du back-office (listes des chauffeurs et des véhicules) : en-têtes triables et lignes en colonnes sur
/// grand écran, lignes compactes sans en-têtes en dessous de [largeurTableau].

/// Largeur d'écran à partir de laquelle les lignes s'affichent en colonnes.
const double largeurTableau = 900;

/// Colonne d'un [TableauGestion] : [id] sert au tri ; une colonne sans [triable] n'a pas de flèche.
class ColonneTableau<C> {
  const ColonneTableau(this.id, this.libelle, {this.flex = 1, this.triable = true});

  final C id;
  final String libelle;
  final int flex;
  final bool triable;
}

class TableauGestion<C, T> extends StatelessWidget {
  const TableauGestion({
    super.key,
    required this.colonnes,
    required this.lignes,
    required this.cellules,
    required this.compacte,
    required this.cle,
    required this.onTap,
    required this.tri,
    required this.croissant,
    required this.onTri,
    required this.vide,
  });

  final List<ColonneTableau<C>> colonnes;
  final List<T> lignes;

  /// Une cellule par colonne, dans l'ordre de [colonnes].
  final List<Widget> Function(T) cellules;

  /// Ligne d'un petit écran.
  final Widget Function(T) compacte;

  /// Suffixe de la clé de la ligne (`ligne-<cle>`), pour les tests.
  final String Function(T) cle;
  final void Function(T) onTap;
  final C tri;
  final bool croissant;
  final ValueChanged<C> onTri;
  final String vide;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final large = MediaQuery.sizeOf(context).width >= largeurTableau;
    if (lignes.isEmpty) return ListeGestion(lignes: const [], vide: vide);
    return CarteGestion(
      padding: EdgeInsets.zero,
      child: Column(children: [
        if (large) _entetes(context),
        for (var i = 0; i < lignes.length; i++) ...[
          if (i > 0 || large)
            Divider(height: 1, indent: 20, endIndent: 20, color: scheme.outlineVariant.withValues(alpha: 0.5)),
          InkWell(
            key: Key('ligne-${cle(lignes[i])}'),
            onTap: () => onTap(lignes[i]),
            hoverColor: scheme.onSurface.withValues(alpha: 0.04),
            child: Padding(
              padding: EdgeInsets.symmetric(horizontal: large ? 20 : 16, vertical: 12),
              child: large
                  ? Row(children: [
                      for (final (j, cellule) in cellules(lignes[i]).indexed)
                        Expanded(flex: colonnes[j].flex, child: cellule),
                    ])
                  : compacte(lignes[i]),
            ),
          ),
        ],
      ]),
    );
  }

  Widget _entetes(BuildContext context) {
    final theme = Theme.of(context);
    final style = theme.textTheme.labelLarge?.copyWith(color: theme.colorScheme.onSurfaceVariant);
    Widget entete(ColonneTableau<C> c) {
      final actif = c.triable && tri == c.id;
      final texte = Text(c.libelle,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: style?.copyWith(fontWeight: actif ? FontWeight.w800 : FontWeight.w600));
      return Expanded(
        flex: c.flex,
        child: Align(
          alignment: Alignment.centerLeft,
          child: !c.triable
              ? Padding(padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 6), child: texte)
              : InkWell(
                  key: Key('tri-${c.id is Enum ? (c.id as Enum).name : c.id}'),
                  borderRadius: BorderRadius.circular(8),
                  onTap: () => onTri(c.id),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 6),
                    child: Row(mainAxisSize: MainAxisSize.min, children: [
                      Flexible(child: texte),
                      const SizedBox(width: 4),
                      Icon(
                        !actif
                            ? Icons.unfold_more_rounded
                            : (croissant ? Icons.arrow_upward_rounded : Icons.arrow_downward_rounded),
                        size: 16,
                        color: actif ? theme.colorScheme.primary : theme.colorScheme.outline,
                      ),
                    ]),
                  ),
                ),
        ),
      );
    }

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 6),
      child: Row(children: [for (final c in colonnes) entete(c)]),
    );
  }
}

/// Barre au-dessus d'un tableau : recherche filtrée pendant la frappe, précédée du nombre de lignes affichées,
/// action à droite.
class BarreRechercheGestion extends StatelessWidget {
  const BarreRechercheGestion({
    super.key,
    required this.cleChamp,
    required this.controleur,
    required this.indication,
    required this.filtres,
    required this.onChanged,
    required this.nombre,
    required this.icone,
    this.action,
  });

  final Key cleChamp;
  final TextEditingController controleur;
  final String indication;
  final List<TextInputFormatter> filtres;
  final ValueChanged<String> onChanged;
  final int nombre;
  final IconData icone;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final compteur = Container(
      key: const Key('compteur-liste'),
      margin: const EdgeInsets.only(left: 8, right: 4),
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(color: scheme.surfaceContainerHigh, borderRadius: BorderRadius.circular(20)),
      child: Row(mainAxisSize: MainAxisSize.min, children: [
        Icon(icone, size: 16, color: scheme.onSurfaceVariant),
        const SizedBox(width: 4),
        Text('$nombre', style: TextStyle(fontWeight: FontWeight.w700, color: scheme.onSurfaceVariant)),
      ]),
    );
    final recherche = TextField(
      key: cleChamp,
      controller: controleur,
      decoration: decorationChampPremium(context,
              hint: indication,
              suffixe: controleur.text.isEmpty
                  ? null
                  : IconButton(
                      tooltip: 'Effacer',
                      icon: const Icon(Icons.close_rounded),
                      onPressed: () {
                        controleur.clear();
                        onChanged('');
                      },
                    ))
          .copyWith(prefixIcon: compteur, prefixIconConstraints: const BoxConstraints()),
      inputFormatters: filtres,
      textInputAction: TextInputAction.search,
      onChanged: onChanged,
    );
    if (MediaQuery.sizeOf(context).width < 700) {
      return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        recherche,
        if (action != null) ...[const SizedBox(height: 10), Align(alignment: Alignment.centerRight, child: action)],
      ]);
    }
    return Row(children: [
      Expanded(
        child: Align(
          alignment: Alignment.centerLeft,
          child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 420), child: recherche),
        ),
      ),
      if (action != null) ...[const SizedBox(width: 12), action!],
    ]);
  }
}

/// Pastille compacte : point coloré et libellé, sur fond neutre (présence, statut).
class PastillePoint extends StatelessWidget {
  const PastillePoint(this.texte, this.couleur, {super.key});

  final String texte;
  final Color couleur;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(color: scheme.surfaceContainerHigh, borderRadius: BorderRadius.circular(6)),
      child: Row(mainAxisSize: MainAxisSize.min, children: [
        Container(width: 7, height: 7, decoration: BoxDecoration(color: couleur, shape: BoxShape.circle)),
        const SizedBox(width: 5),
        Text(texte, style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: scheme.onSurface)),
      ]),
    );
  }
}
