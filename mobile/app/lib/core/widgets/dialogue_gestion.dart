import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../utils/formatters.dart';
import 'ui_premium.dart';

/// Ouvre une [DialogueGestion] : feuille montant du bas sur téléphone, fenêtre centrée sur grand écran. Toucher à côté
/// ne la ferme pas, pour ne pas perdre la saisie.
Future<T?> ouvrirDialogueGestion<T>(BuildContext context, WidgetBuilder dialogue) => ecranEtroit(context)
    ? showModalBottomSheet<T>(
        context: context,
        isDismissible: false,
        enableDrag: false,
        showDragHandle: false,
        isScrollControlled: true,
        useSafeArea: true,
        constraints: BoxConstraints(maxHeight: MediaQuery.sizeOf(context).height * 0.92),
        builder: dialogue,
      )
    : showDialog<T>(context: context, barrierDismissible: false, builder: dialogue);

/// Fenêtre d'action du back-office, ouverte par [ouvrirDialogueGestion] : titre, sujet, contenu, actions en pied,
/// fermeture par la croix ou « Annuler ». Sur téléphone, même style que « Plus ».
class DialogueGestion extends StatelessWidget {
  const DialogueGestion({
    super.key,
    required this.icone,
    required this.titre,
    this.sousTitre,
    required this.child,
    required this.actions,
    this.alerte = false,
    this.largeur = 500,
  });

  /// Largeur maximale de la fenêtre.
  final double largeur;

  final IconData icone;
  final String titre;
  final String? sousTitre;
  final Widget child;
  final List<Widget> actions;

  /// Action sensible : pastille teintée d'erreur.
  final bool alerte;

  Widget _feuille(BuildContext context) {
    final fermer = IconButton(
      tooltip: 'Fermer',
      onPressed: () => Navigator.maybePop(context),
      icon: Icon(Icons.close_rounded, color: Theme.of(context).colorScheme.onSurfaceVariant),
    );
    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SafeArea(
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(16, 10, 16, 20),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Row(children: [
              Expanded(child: Padding(padding: const EdgeInsets.only(top: 10), child: TitreFeuille(titre))),
              fermer,
            ]),
            if (sousTitre != null) ...[
              CarteListe(children: [LignePremium(icone: icone, titre: sousTitre!)]),
              const SizedBox(height: 16),
            ],
            child,
            const SizedBox(height: 16),
            // L'action d'abord, le renoncement en dessous.
            for (final (i, action) in actions.reversed.indexed) ...[if (i > 0) const SizedBox(height: 4), action],
          ]),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    if (context.findAncestorWidgetOfExactType<BottomSheet>() != null) return _feuille(context);
    return Dialog(
      insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
      backgroundColor: scheme.surfaceContainerLowest,
      child: ConstrainedBox(
        constraints: BoxConstraints(maxWidth: largeur),
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(24, 22, 24, 20),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Container(
                width: 48,
                height: 48,
                decoration: BoxDecoration(
                  color: alerte ? scheme.errorContainer : scheme.primaryContainer,
                  borderRadius: BorderRadius.circular(14),
                ),
                child: Icon(icone, color: alerte ? scheme.onErrorContainer : scheme.onPrimaryContainer),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(titre, style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800)),
                  if (sousTitre != null)
                    Padding(
                      padding: const EdgeInsets.only(top: 2),
                      child: Text(sousTitre!,
                          style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
                    ),
                ]),
              ),
              IconButton(
                tooltip: 'Fermer',
                onPressed: () => Navigator.maybePop(context),
                icon: Icon(Icons.close_rounded, color: scheme.onSurfaceVariant),
              ),
            ]),
            const SizedBox(height: 20),
            child,
            const SizedBox(height: 22),
            Wrap(
              alignment: WrapAlignment.end,
              crossAxisAlignment: WrapCrossAlignment.center,
              spacing: 10,
              runSpacing: 10,
              children: actions,
            ),
          ]),
        ),
      ),
    );
  }
}

/// Ligne de contexte (« Crédit disponible » → « 12 000 FCFA ») dans un encadré crème.
class ResumeGestion extends StatelessWidget {
  const ResumeGestion({super.key, required this.lignes});

  final List<(String, String)> lignes;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
      decoration: BoxDecoration(color: scheme.surfaceContainerLow, borderRadius: BorderRadius.circular(14)),
      child: Column(children: [
        for (final (libelle, valeur) in lignes)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: Row(children: [
              Expanded(
                  child: Text(libelle, style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant))),
              Text(valeur, style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w800)),
            ]),
          ),
      ]),
    );
  }
}

/// Montant saisi dans un [ChampMontant] (chiffres seulement), ou `null`.
int? montantSaisi(TextEditingController c) => int.tryParse(c.text.replaceAll(RegExp(r'[^0-9]'), ''));

/// Champ montant en FCFA : gros chiffres centrés, groupés par milliers pendant la frappe, montants rapides en
/// dessous. Le montant se lit avec [montantSaisi].
class ChampMontant extends StatelessWidget {
  const ChampMontant({
    super.key,
    required this.controleur,
    this.cle,
    this.erreur,
    this.aide,
    this.rapides = const [],
    this.onChanged,
    this.autofocus = true,
  });

  final TextEditingController controleur;
  final Key? cle;
  final String? erreur;
  final String? aide;

  /// Montants proposés en un toucher (libellé, valeur).
  final List<(String, int)> rapides;
  final VoidCallback? onChanged;
  final bool autofocus;

  static String grouper(int montant) => fcfa(montant).replaceAll(' FCFA', '');

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      TextField(
        key: cle,
        controller: controleur,
        autofocus: autofocus,
        keyboardType: TextInputType.number,
        textAlign: TextAlign.center,
        inputFormatters: [
          FilteringTextInputFormatter.digitsOnly,
          LengthLimitingTextInputFormatter(8),
          const _Milliers(),
        ],
        style: theme.textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.w900, letterSpacing: 0.5),
        decoration: decorationChampPremium(context, hint: '0', erreur: erreur, aide: aide, suffixeTexte: 'FCFA'),
        onChanged: (_) => onChanged?.call(),
      ),
      if (rapides.isNotEmpty) ...[
        const SizedBox(height: 12),
        Wrap(spacing: 8, runSpacing: 8, alignment: WrapAlignment.center, children: [
          for (final (libelle, valeur) in rapides)
            ActionChip(
              label: Text(libelle),
              labelStyle: TextStyle(fontWeight: FontWeight.w700, color: scheme.onSurface),
              backgroundColor: scheme.surfaceContainerLow,
              side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
              shape: const StadiumBorder(),
              onPressed: () {
                final texte = grouper(valeur);
                controleur.value =
                    TextEditingValue(text: texte, selection: TextSelection.collapsed(offset: texte.length));
                onChanged?.call();
              },
            ),
        ]),
      ],
    ]);
  }
}

/// Groupe les chiffres par milliers (« 12 500 ») pendant la frappe.
class _Milliers extends TextInputFormatter {
  const _Milliers();

  @override
  TextEditingValue formatEditUpdate(TextEditingValue ancien, TextEditingValue nouveau) {
    final chiffres = nouveau.text.replaceAll(RegExp(r'[^0-9]'), '');
    if (chiffres.isEmpty) return const TextEditingValue();
    final texte = ChampMontant.grouper(int.parse(chiffres));
    return TextEditingValue(text: texte, selection: TextSelection.collapsed(offset: texte.length));
  }
}

/// Bouton principal d'une [DialogueGestion] : indicateur pendant l'envoi.
class BoutonDialogue extends StatelessWidget {
  const BoutonDialogue({super.key, required this.libelle, required this.icone, this.onPressed, this.occupe = false});

  final String libelle;
  final IconData icone;
  final VoidCallback? onPressed;
  final bool occupe;

  @override
  Widget build(BuildContext context) => FilledButton(
        onPressed: occupe ? null : onPressed,
        style: FilledButton.styleFrom(
          minimumSize: const Size(150, 48),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
        ),
        child: contenuBouton(context, libelle, icone: icone, occupe: occupe),
      );
}

/// Refus du serveur affiché dans la fenêtre, sans la fermer.
class ErreurDialogue extends StatelessWidget {
  const ErreurDialogue(this.message, {super.key});

  final String message;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(12)),
      child: Row(children: [
        Icon(Icons.error_outline_rounded, color: scheme.onErrorContainer),
        const SizedBox(width: 10),
        Expanded(child: Text(message, style: TextStyle(color: scheme.onErrorContainer))),
      ]),
    );
  }
}

/// Titre numéroté d'une section de formulaire (fenêtre ou page) ; à partir de la deuxième, un filet au-dessus.
class EtapeDialogue extends StatelessWidget {
  const EtapeDialogue({super.key, required this.numero, required this.titre, this.detail});

  final int numero;
  final String titre;
  final String? detail;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final titreSection = Padding(
      padding: const EdgeInsets.only(top: 18, bottom: 10),
      child: Row(children: [
        Container(
          width: 24,
          height: 24,
          alignment: Alignment.center,
          decoration: BoxDecoration(color: scheme.primaryContainer, shape: BoxShape.circle),
          child: Text('$numero',
              style: theme.textTheme.labelMedium?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
        ),
        const SizedBox(width: 10),
        Flexible(child: Text(titre, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800))),
        if (detail != null) ...[
          const SizedBox(width: 8),
          Expanded(
            child: Text(detail!,
                overflow: TextOverflow.ellipsis,
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
          ),
        ],
      ]),
    );
    // Sections suivantes : un filet les sépare de la précédente.
    if (numero == 1) return titreSection;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.only(top: 22),
        child: Divider(height: 1, color: scheme.outlineVariant.withValues(alpha: 0.5)),
      ),
      titreSection,
    ]);
  }
}

/// Pastilles de choix (une seule valeur) aux couleurs du back-office.
class ChoixPastilles<T> extends StatelessWidget {
  const ChoixPastilles({super.key, required this.options, required this.selection, required this.onChanged});

  final List<(T, String)> options;
  final T selection;
  final ValueChanged<T> onChanged;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Wrap(spacing: 8, runSpacing: 8, children: [
      for (final (valeur, libelle) in options)
        ChoiceChip(
          label: Text(libelle),
          selected: valeur == selection,
          showCheckmark: false,
          labelStyle: TextStyle(
              fontWeight: valeur == selection ? FontWeight.w800 : FontWeight.w600,
              color: valeur == selection ? scheme.onPrimaryContainer : scheme.onSurface),
          selectedColor: scheme.primaryContainer,
          backgroundColor: scheme.surfaceContainerLow,
          side: BorderSide(color: valeur == selection ? scheme.primary : scheme.outlineVariant.withValues(alpha: 0.6)),
          shape: const StadiumBorder(),
          onSelected: (_) => onChanged(valeur),
        ),
    ]);
  }
}

/// Rappel discret en bas d'une fenêtre (règle de gestion).
class NoteDialogue extends StatelessWidget {
  const NoteDialogue(this.texte, {super.key});

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Icon(Icons.info_outline_rounded, size: 16, color: scheme.onSurfaceVariant),
      const SizedBox(width: 8),
      Expanded(
        child: Text(texte, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4)),
      ),
    ]);
  }
}

/// Informations affichées dans un formulaire sans pouvoir y être modifiées : grisées, avec un cadenas, et une
/// indication de l'endroit où elles se changent le cas échéant (« via Changer de véhicule »).
class InformationsNonModifiables extends StatelessWidget {
  const InformationsNonModifiables({super.key, required this.lignes, this.titre = 'Non modifiable ici'});

  final String titre;

  /// (libellé, valeur, où la changer — facultatif)
  final List<(String, String, String?)> lignes;

  @override
  Widget build(BuildContext context) {
    if (lignes.isEmpty) return const SizedBox.shrink();
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final discret = theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant);
    return Container(
      key: const Key('informations-non-modifiables'),
      padding: const EdgeInsets.fromLTRB(14, 10, 14, 10),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerHighest.withValues(alpha: 0.45),
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.5)),
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          Icon(Icons.lock_outline_rounded, size: 16, color: scheme.onSurfaceVariant),
          const SizedBox(width: 6),
          Text(titre, style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w700, color: scheme.onSurfaceVariant)),
        ]),
        const SizedBox(height: 6),
        for (final (libelle, valeur, ou) in lignes)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              SizedBox(width: 150, child: Text(libelle, style: discret)),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(valeur,
                      style: theme.textTheme.bodyMedium
                          ?.copyWith(fontWeight: FontWeight.w600, color: scheme.onSurface.withValues(alpha: 0.7))),
                  if (ou != null) Text(ou, style: discret?.copyWith(fontStyle: FontStyle.italic)),
                ]),
              ),
            ]),
          ),
      ]),
    );
  }
}
