import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/repositories/chauffeur_repository.dart';

/// Paramètres de crédit d'un chauffeur (administrateur) : plafond du niveau ou plafond personnalisé, retenue
/// automatique sur le solde Yango. Renvoie `true` si quelque chose a été enregistré.
Future<bool> modifierParametresCredit(BuildContext context, ChauffeurRepository repository, FicheChauffeur chauffeur,
    {required int plafondActuel, required String niveauLibelle}) async {
  final ok = await ouvrirPageFormulaire<bool>(
    context,
    (_) => _ParametresCredit(
        repository: repository, chauffeur: chauffeur, plafondActuel: plafondActuel, niveauLibelle: niveauLibelle),
  );
  if (ok != true || !context.mounted) return false;
  ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Paramètres enregistrés')));
  return true;
}

class _ParametresCredit extends StatefulWidget {
  const _ParametresCredit(
      {required this.repository, required this.chauffeur, required this.plafondActuel, required this.niveauLibelle});

  final ChauffeurRepository repository;
  final FicheChauffeur chauffeur;
  final int plafondActuel;
  final String niveauLibelle;

  @override
  State<_ParametresCredit> createState() => _ParametresCreditState();
}

class _ParametresCreditState extends State<_ParametresCredit> {
  late bool _personnalise = widget.chauffeur.plafondPersonnalise != null;
  late final _plafond = TextEditingController(
      text: widget.chauffeur.plafondPersonnalise == null ? '' : ChampMontant.grouper(widget.chauffeur.plafondPersonnalise!));
  late bool _retenue = widget.chauffeur.retenueAutorisee;
  bool _envoi = false;
  bool _tente = false;
  String? _erreurServeur;

  @override
  void dispose() {
    _plafond.dispose();
    super.dispose();
  }

  int? get _plafondChoisi => _personnalise ? montantSaisi(_plafond) : null;

  String? get _erreurPlafond {
    if (!_personnalise) return null;
    final m = montantSaisi(_plafond);
    if (m == null) return _tente ? 'Saisissez le plafond personnalisé' : null;
    if (m > 10000000) return 'Plafond trop élevé';
    return null;
  }

  bool get _modifie =>
      _plafondChoisi != widget.chauffeur.plafondPersonnalise || _retenue != widget.chauffeur.retenueAutorisee;

  Future<void> _enregistrer() async {
    setState(() {
      _tente = true;
      _erreurServeur = null;
    });
    if (_erreurPlafond != null || (_personnalise && montantSaisi(_plafond) == null)) return;
    setState(() => _envoi = true);
    try {
      await widget.repository
          .modifierCredit(widget.chauffeur.id, plafondPersonnalise: _plafondChoisi, retenueAutorisee: _retenue)
          .ouEchec();
      if (mounted) Navigator.pop(context, true);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreurServeur = f.message;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return PageFormulaireGestion(
      occupe: _envoi,
      largeur: 640,
      icone: Icons.tune_rounded,
      titre: 'Paramètres de crédit',
      sousTitre: widget.chauffeur.nomComplet,
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-enregistrer-parametres'),
          libelle: 'Enregistrer',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _modifie ? _enregistrer : null,
        ),
      ],
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Text('Plafond d\'avance', style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
        const SizedBox(height: 4),
        Text('Plafond appliqué aujourd\'hui : ${fcfa(widget.plafondActuel)} (niveau ${widget.niveauLibelle})',
            style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        const SizedBox(height: 10),
        SegmentedButton<bool>(
          key: const Key('choix-plafond'),
          segments: const [
            ButtonSegment(value: false, label: Text('Plafond du niveau'), icon: Icon(Icons.military_tech_outlined)),
            ButtonSegment(value: true, label: Text('Personnalisé'), icon: Icon(Icons.edit_outlined)),
          ],
          selected: {_personnalise},
          showSelectedIcon: false,
          onSelectionChanged: (choix) => setState(() {
            _personnalise = choix.first;
            _erreurServeur = null;
          }),
        ),
        AnimatedSize(
          duration: const Duration(milliseconds: 200),
          alignment: Alignment.topCenter,
          child: _personnalise
              ? Padding(
                  padding: const EdgeInsets.only(top: 12),
                  child: ChampMontant(
                    controleur: _plafond,
                    cle: const Key('champ-plafond-personnalise'),
                    erreur: _erreurPlafond,
                    aide: 'Remplace le plafond du niveau tant qu\'il est défini',
                    rapides: [for (final v in const [10000, 25000, 50000, 100000]) (fcfa(v), v)],
                    onChanged: () => setState(() {}),
                  ),
                )
              : const SizedBox(width: double.infinity),
        ),
        const SizedBox(height: 20),
        Container(
          padding: const EdgeInsets.fromLTRB(14, 10, 8, 10),
          decoration: BoxDecoration(
            color: _retenue ? scheme.primaryContainer.withValues(alpha: 0.45) : scheme.surfaceContainerLow,
            borderRadius: BorderRadius.circular(14),
          ),
          child: Row(children: [
            Icon(Icons.autorenew_rounded, color: scheme.onSurfaceVariant),
            const SizedBox(width: 12),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('Retenue automatique', style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
                Text('Prélève les échéances sur le solde Yango. Seulement si la convention signée le prévoit.',
                    style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.35)),
              ]),
            ),
            Switch(
              key: const Key('interrupteur-retenue'),
              value: _retenue,
              onChanged: (v) => setState(() => _retenue = v),
            ),
          ]),
        ),
        if (!_modifie) ...[
          const SizedBox(height: 10),
          Text('Aucune modification pour l\'instant.',
              textAlign: TextAlign.center,
              style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        ],
        if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
      ]),
    );
  }
}
