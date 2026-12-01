import 'package:flutter/material.dart';
import 'package:fpdart/fpdart.dart' show Either;

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/selecteur_date.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/modification_chauffeur.dart';

/// Modification de l'identité d'un chauffeur (ADR 0026), pour le prospecteur comme pour la gestion. Seuls les
/// champs changés partent au serveur ; un téléphone ou un permis laissé vide reste inchangé. Renvoie `true` une
/// fois la modification enregistrée.
Future<bool> modifierChauffeur(
  BuildContext context, {
  required IdentiteModifiable actuelle,
  required Future<Either<Failure, Object?>> Function(ModificationChauffeur) enregistrer,
  String? note,
  List<(String, String, String?)> nonModifiables = const [],
}) async {
  final ok = await ouvrirPageFormulaire<bool>(
    context,
    (_) => _ModificationChauffeur(actuelle: actuelle, enregistrer: enregistrer, note: note, nonModifiables: nonModifiables),
  );
  if (ok == true && context.mounted) {
    ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Chauffeur modifié')));
  }
  return ok == true;
}

/// « +2250701020304 » → « 07 01 02 03 04 », comme le formateur de saisie.
String _telephoneAffiche(String? telephone) {
  if (telephone == null) return '';
  final chiffres = telephone.replaceAll(RegExp(r'\D'), '');
  final local = chiffres.length > 10 && chiffres.startsWith('225') ? chiffres.substring(3) : chiffres;
  final groupes = <String>[];
  for (var i = 0; i < local.length; i += 2) {
    groupes.add(local.substring(i, i + 2 > local.length ? local.length : i + 2));
  }
  return groupes.join(' ');
}

class _ModificationChauffeur extends StatefulWidget {
  const _ModificationChauffeur(
      {required this.actuelle, required this.enregistrer, this.note, this.nonModifiables = const []});

  final IdentiteModifiable actuelle;
  final Future<Either<Failure, Object?>> Function(ModificationChauffeur) enregistrer;
  final String? note;
  final List<(String, String, String?)> nonModifiables;

  @override
  State<_ModificationChauffeur> createState() => _ModificationChauffeurState();
}

class _ModificationChauffeurState extends State<_ModificationChauffeur> {
  final _formulaire = GlobalKey<FormState>();
  late final _prenom = TextEditingController(text: widget.actuelle.prenom ?? '');
  late final _nom = TextEditingController(text: widget.actuelle.nom ?? '');
  late final _telephone = TextEditingController(text: _telephoneAffiche(widget.actuelle.telephone));
  late final _permis = TextEditingController(text: widget.actuelle.numeroPermis ?? '');
  late DateTime? _delivreLe = widget.actuelle.permisDelivreLe;
  late DateTime? _expireLe = widget.actuelle.permisExpireLe;
  late DateTime? _naissance = widget.actuelle.dateNaissance;
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    for (final c in [_prenom, _nom, _telephone, _permis]) {
      c.dispose();
    }
    super.dispose();
  }

  static bool _memeJour(DateTime? a, DateTime? b) =>
      a == null || b == null ? a == b : a.year == b.year && a.month == b.month && a.day == b.day;

  ModificationChauffeur _modification() {
    final a = widget.actuelle;
    String? change(String saisi, String? actuel) => saisi.isEmpty || saisi == (actuel ?? '') ? null : saisi;
    final telephone = _telephone.text.replaceAll(' ', '');
    final telephoneActuel = _telephoneAffiche(a.telephone).replaceAll(' ', '');
    return ModificationChauffeur(
      prenom: change(Saisies.nettoyer(_prenom.text), a.prenom),
      nom: change(Saisies.nettoyer(_nom.text), a.nom),
      telephone: change(telephone, telephoneActuel),
      numeroPermis: change(Saisies.nettoyer(_permis.text), a.numeroPermis),
      permisDelivreLe: _memeJour(_delivreLe, a.permisDelivreLe) ? null : _delivreLe,
      permisExpireLe: _memeJour(_expireLe, a.permisExpireLe) ? null : _expireLe,
      dateNaissance: _memeJour(_naissance, a.dateNaissance) ? null : _naissance,
    );
  }

  Future<void> _enregistrer() async {
    setState(() => _erreur = null);
    if (!_formulaire.currentState!.validate()) return;
    final modification = _modification();
    if (modification.vide) {
      Navigator.pop(context, false);
      return;
    }
    setState(() => _envoi = true);
    try {
      await widget.enregistrer(modification).ouEchec();
      if (mounted) Navigator.pop(context, true);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreur = f.message;
        });
      }
    }
  }

  Widget _date(Key cle, String libelle, DateTime? valeur, Future<void> Function() choisir) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Material(
      color: scheme.surfaceContainerLow,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(rayonChampPremium),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5)),
      ),
      child: InkWell(
        key: cle,
        borderRadius: BorderRadius.circular(rayonChampPremium),
        onTap: _envoi ? null : choisir,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
          child: Row(children: [
            Icon(Icons.event_rounded, color: scheme.onSurfaceVariant),
            const SizedBox(width: 10),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(libelle,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
                Text(valeur == null ? 'Non renseignée' : date(valeur),
                    style: theme.textTheme.bodyMedium
                        ?.copyWith(fontWeight: valeur == null ? FontWeight.w500 : FontWeight.w700)),
              ]),
            ),
          ]),
        ),
      ),
    );
  }

  /// Deux champs côte à côte, l'un sous l'autre sur un écran étroit.
  Widget _paire(Widget a, Widget b) => LayoutBuilder(
        builder: (_, c) => c.maxWidth < 420
            ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [a, const SizedBox(height: 12), b])
            : Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Expanded(child: a),
                const SizedBox(width: 12),
                Expanded(child: b),
              ]),
      );

  @override
  Widget build(BuildContext context) {
    final aujourdhui = DateTime.now();
    final masque = widget.actuelle.telephoneMasque;
    InputDecoration deco(String libelle, IconData icone, {String? hint, String? aide}) =>
        decorationChampPremium(context, icone: icone, hint: hint, aide: aide).copyWith(labelText: libelle);
    return PageFormulaireGestion(
      occupe: _envoi,
      icone: Icons.edit_rounded,
      titre: 'Modifier le chauffeur',
      sousTitre: 'Seuls les champs changés sont envoyés',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context, false), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-enregistrer-modification'),
          libelle: 'Enregistrer',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _enregistrer,
        ),
      ],
      child: Form(
        key: _formulaire,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const EtapeDialogue(numero: 1, titre: 'Identité'),
          _paire(
            TextFormField(
              key: const Key('modif-nom'),
              controller: _nom,
              textCapitalization: TextCapitalization.words,
              inputFormatters: Saisies.nom,
              decoration: deco('Nom', Icons.badge_outlined),
              validator: Saisies.validerNom,
            ),
            TextFormField(
              key: const Key('modif-prenom'),
              controller: _prenom,
              textCapitalization: TextCapitalization.words,
              inputFormatters: Saisies.nom,
              decoration: deco('Prénom', Icons.person_outline_rounded),
              validator: Saisies.validerNom,
            ),
          ),
          const SizedBox(height: 12),
          _paire(
            TextFormField(
              key: const Key('modif-telephone'),
              controller: _telephone,
              keyboardType: TextInputType.phone,
              inputFormatters: [FormateurTelephone()],
              decoration: deco('Téléphone', Icons.phone_iphone_rounded,
                  hint: masque ?? '07 00 00 00 00',
                  aide: widget.actuelle.telephone == null ? 'Vide : inchangé' : 'Numéro de connexion du chauffeur'),
              validator: (v) {
                final n = (v ?? '').replaceAll(' ', '');
                return n.isNotEmpty && n.length != 10 ? 'Numéro à 10 chiffres' : null;
              },
            ),
            _date(const Key('modif-naissance'), 'Date de naissance', _naissance, () async {
              final d = await choisirDate(context,
                  titre: 'Date de naissance',
                  initiale: _naissance ?? DateTime(aujourdhui.year - 30),
                  premiere: DateTime(1940),
                  derniere: DateTime(aujourdhui.year - 18));
              if (d != null) setState(() => _naissance = d);
            }),
          ),
          const EtapeDialogue(numero: 2, titre: 'Permis de conduire'),
          TextFormField(
            key: const Key('modif-permis'),
            controller: _permis,
            textCapitalization: TextCapitalization.characters,
            inputFormatters: Saisies.document,
            decoration: deco('Numéro du permis', Icons.credit_card_rounded,
                aide: widget.actuelle.numeroPermis == null ? 'Numéro actuel non lu — vide : inchangé' : null),
            validator: (v) => Saisies.validerDocument(v, obligatoire: false),
          ),
          const SizedBox(height: 12),
          _paire(
            _date(const Key('modif-delivrance'), 'Délivré le', _delivreLe, () async {
              final d = await choisirDate(context,
                  titre: 'Délivré le',
                  initiale: _delivreLe ?? DateTime(aujourdhui.year - 2),
                  premiere: DateTime(1970),
                  derniere: aujourdhui);
              if (d != null) setState(() => _delivreLe = d);
            }),
            _date(const Key('modif-expiration'), 'Expire le', _expireLe, () async {
              final d = await choisirDate(context,
                  titre: 'Expire le',
                  initiale: _expireLe ?? DateTime(aujourdhui.year + 2),
                  premiere: aujourdhui,
                  derniere: DateTime(aujourdhui.year + 20));
              if (d != null) setState(() => _expireLe = d);
            }),
          ),
          if (widget.nonModifiables.isNotEmpty) ...[
            const SizedBox(height: 16),
            InformationsNonModifiables(lignes: widget.nonModifiables),
          ],
          if (widget.note != null) ...[const SizedBox(height: 14), NoteDialogue(widget.note!)],
          if (_erreur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreur!)],
        ]),
      ),
    );
  }
}
