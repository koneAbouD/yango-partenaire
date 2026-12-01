import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/gains.dart';
import '../../domain/repositories/prospection_repository.dart';

/// Création de la fiche d'un prospecteur (administrateur) : identité, statut et autonomie (ADR 0025), avec un
/// aperçu de la fiche qui se met à jour pendant la saisie. Renvoie le prospecteur créé, ou `null` si l'on abandonne.
Future<Prospecteur?> ajouterProspecteur(BuildContext context, ProspectionRepository repository) async {
  final cree = await ouvrirPageFormulaire<Prospecteur>(context, (_) => _AjoutProspecteur(repository: repository));
  if (cree != null && context.mounted) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('${cree.nom} rejoint l\'équipe terrain')));
  }
  return cree;
}

class _AjoutProspecteur extends StatefulWidget {
  const _AjoutProspecteur({required this.repository});

  final ProspectionRepository repository;

  @override
  State<_AjoutProspecteur> createState() => _AjoutProspecteurState();
}

class _AjoutProspecteurState extends State<_AjoutProspecteur> {
  final _formulaire = GlobalKey<FormState>();
  final _nom = TextEditingController();
  final _telephone = TextEditingController();
  String _type = 'INDEPENDANT';
  bool _creationDirecte = false;
  bool _envoi = false;
  String? _erreurServeur;

  @override
  void initState() {
    super.initState();
    // L'aperçu suit la saisie.
    for (final c in [_nom, _telephone]) {
      c.addListener(() => setState(() {}));
    }
  }

  @override
  void dispose() {
    _nom.dispose();
    _telephone.dispose();
    super.dispose();
  }

  String get _chiffres => _telephone.text.replaceAll(' ', '');

  Future<void> _creer() async {
    setState(() => _erreurServeur = null);
    if (!_formulaire.currentState!.validate()) return;
    setState(() => _envoi = true);
    try {
      final cree = await widget.repository
          .creerProspecteur(Saisies.nettoyer(_nom.text), _chiffres, _type, creationDirecte: _creationDirecte)
          .ouEchec();
      if (mounted) Navigator.pop(context, cree);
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
    return PageFormulaireGestion(
      occupe: _envoi,
      icone: Icons.person_add_alt_1_rounded,
      titre: 'Nouveau prospecteur',
      sousTitre: 'Il se connecte à l\'application mobile avec ce numéro',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-creer-prospecteur'),
          libelle: 'Créer le prospecteur',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _creer,
        ),
      ],
      child: Form(
        key: _formulaire,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          _Apercu(
            nom: Saisies.nettoyer(_nom.text),
            telephone: _telephone.text,
            salarie: _type == 'SALARIE',
            creationDirecte: _creationDirecte,
          ),
          const EtapeDialogue(numero: 1, titre: 'Identité'),
          TextFormField(
            key: const Key('prospecteur-nom'),
            controller: _nom,
            autofocus: true,
            textCapitalization: TextCapitalization.words,
            textInputAction: TextInputAction.next,
            inputFormatters: Saisies.nom,
            decoration: decorationChampPremium(context, icone: Icons.badge_outlined, hint: 'Nom et prénom')
                .copyWith(labelText: 'Nom complet'),
            validator: Saisies.validerNom,
          ),
          const SizedBox(height: 12),
          TextFormField(
            key: const Key('prospecteur-telephone'),
            controller: _telephone,
            keyboardType: TextInputType.phone,
            inputFormatters: [FormateurTelephone()],
            style: const TextStyle(fontWeight: FontWeight.w700, letterSpacing: 1),
            decoration: decorationChampPremium(context,
                    icone: Icons.phone_iphone_rounded, hint: '07 00 00 00 00', aide: 'Numéro ivoirien à 10 chiffres')
                .copyWith(labelText: 'Téléphone', prefixText: '+225  '),
            validator: (_) => _chiffres.length != FormateurTelephone.chiffres ? 'Numéro à 10 chiffres' : null,
            onFieldSubmitted: (_) => _envoi ? null : _creer(),
          ),
          const EtapeDialogue(numero: 2, titre: 'Statut'),
          Row(children: [
            Expanded(
              child: _CarteChoix(
                cle: const Key('prospecteur-type-INDEPENDANT'),
                icone: Icons.directions_walk_rounded,
                titre: 'Indépendant',
                detail: 'Travaille à son compte',
                choisi: _type == 'INDEPENDANT',
                onTap: () => setState(() => _type = 'INDEPENDANT'),
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: _CarteChoix(
                cle: const Key('prospecteur-type-SALARIE'),
                icone: Icons.work_outline_rounded,
                titre: 'Salarié',
                detail: 'Membre de l\'équipe TMK',
                choisi: _type == 'SALARIE',
                onTap: () => setState(() => _type = 'SALARIE'),
              ),
            ),
          ]),
          const EtapeDialogue(numero: 3, titre: 'Autonomie', detail: 'modifiable plus tard'),
          _Autonomie(
            actif: _creationDirecte,
            onChanged: (v) => setState(() => _creationDirecte = v),
          ),
          const SizedBox(height: 14),
          const NoteDialogue('Un numéro déjà utilisé par un autre prospecteur est refusé.'),
          if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
        ]),
      ),
    );
  }
}

/// Fiche telle qu'elle apparaîtra dans la liste de l'équipe terrain.
class _Apercu extends StatelessWidget {
  const _Apercu({required this.nom, required this.telephone, required this.salarie, required this.creationDirecte});

  final String nom;
  final String telephone;
  final bool salarie;
  final bool creationDirecte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final vide = nom.isEmpty;
    return AnimatedContainer(
      duration: const Duration(milliseconds: 200),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(18),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [scheme.primaryContainer, Color.lerp(scheme.primaryContainer, scheme.surfaceContainerLowest, 0.5)!],
        ),
        border: Border.all(color: scheme.primary.withValues(alpha: 0.12)),
      ),
      child: Row(children: [
        AvatarInitiales(vide ? '?' : nom, couleur: scheme.surfaceContainerLowest),
        const SizedBox(width: 12),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(
              vide ? 'Nom du prospecteur' : nom,
              key: const Key('apercu-prospecteur-nom'),
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: theme.textTheme.titleMedium?.copyWith(
                fontWeight: FontWeight.w800,
                color: vide ? scheme.onPrimaryContainer.withValues(alpha: 0.5) : scheme.onPrimaryContainer,
              ),
            ),
            const SizedBox(height: 2),
            Text(
              '${telephone.isEmpty ? '+225 ·· ·· ·· ·· ··' : '+225 $telephone'} · ${salarie ? 'Salarié' : 'Indépendant'}',
              style: theme.textTheme.bodySmall?.copyWith(color: scheme.onPrimaryContainer),
            ),
          ]),
        ),
        const SizedBox(width: 8),
        PastilleStatutPremium(
          texte: creationDirecte ? 'Sans validation' : 'Avec validation',
          couleur: creationDirecte ? Colors.deepOrange : Colors.green,
        ),
      ]),
    );
  }
}

class _CarteChoix extends StatelessWidget {
  const _CarteChoix({
    required this.cle,
    required this.icone,
    required this.titre,
    required this.detail,
    required this.choisi,
    required this.onTap,
  });

  final Key cle;
  final IconData icone;
  final String titre;
  final String detail;
  final bool choisi;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Material(
      color: Colors.transparent,
      child: InkWell(
        key: cle,
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 180),
          padding: const EdgeInsets.all(12),
          decoration: BoxDecoration(
            color: choisi ? scheme.primaryContainer.withValues(alpha: 0.55) : scheme.surfaceContainerLow,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(
              color: choisi ? scheme.primary : scheme.outlineVariant.withValues(alpha: 0.6),
              width: choisi ? 1.6 : 1,
            ),
          ),
          child: Row(children: [
            Icon(icone, color: choisi ? scheme.onPrimaryContainer : scheme.onSurfaceVariant),
            const SizedBox(width: 10),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(titre, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
                Text(detail,
                    maxLines: 2,
                    style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
              ]),
            ),
            Icon(
              choisi ? Icons.radio_button_checked_rounded : Icons.radio_button_off_rounded,
              size: 20,
              color: choisi ? scheme.primary : scheme.outline,
            ),
          ]),
        ),
      ),
    );
  }
}

/// Création sans validation (ADR 0025) : désactivée par défaut, ses effets sont rappelés quand on l'active.
class _Autonomie extends StatelessWidget {
  const _Autonomie({required this.actif, required this.onChanged});

  final bool actif;
  final ValueChanged<bool> onChanged;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return AnimatedContainer(
      duration: const Duration(milliseconds: 180),
      padding: const EdgeInsets.fromLTRB(14, 10, 8, 10),
      decoration: BoxDecoration(
        color: actif ? Colors.deepOrange.withValues(alpha: 0.08) : scheme.surfaceContainerLow,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
            color: actif ? Colors.deepOrange.withValues(alpha: 0.5) : scheme.outlineVariant.withValues(alpha: 0.6)),
      ),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Padding(
          padding: const EdgeInsets.only(top: 2),
          child: Icon(actif ? Icons.bolt_rounded : Icons.verified_user_outlined,
              color: actif ? Colors.deepOrange : scheme.onSurfaceVariant),
        ),
        const SizedBox(width: 10),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('Création sans validation', style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
            const SizedBox(height: 2),
            Text(
              actif
                  ? 'Ses chauffeurs sont validés d\'office à la photo du permis (sauf signal anti-fraude) et ses '
                      'nouveaux véhicules ajoutés sans demande.'
                  : 'Ses dossiers de chauffeurs et ses nouveaux véhicules passent par la validation de la gestion.',
              style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.35),
            ),
          ]),
        ),
        Switch(key: const Key('prospecteur-creation-directe'), value: actif, onChanged: onChanged),
      ]),
    );
  }
}
