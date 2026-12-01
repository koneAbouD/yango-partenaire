import 'package:flutter/material.dart';
import 'package:uuid/uuid.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/selecteur_date.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/repositories/chauffeur_repository.dart';
import '../widgets/champs_vehicule.dart';

/// Ajout d'un chauffeur par la gestion (ADR 0023) : dossier validé d'office, profil puis véhicule créés chez Yango.
/// Renvoie l'identifiant du dossier, à suivre dans « Inscriptions », ou `null`.
Future<String?> ajouterChauffeur(BuildContext context, ChauffeurRepository repository) async {
  final id = await ouvrirPageFormulaire<String>(
    context,
    (_) => _AjoutChauffeur(repository: repository),
  );
  if (id != null && context.mounted) {
    ScaffoldMessenger.of(context)
        .showSnackBar(const SnackBar(content: Text('Chauffeur enregistré : création en cours chez Yango')));
  }
  return id;
}

class _AjoutChauffeur extends StatefulWidget {
  const _AjoutChauffeur({required this.repository});

  final ChauffeurRepository repository;

  @override
  State<_AjoutChauffeur> createState() => _AjoutChauffeurState();
}

class _AjoutChauffeurState extends State<_AjoutChauffeur> {
  final _formulaire = GlobalKey<FormState>();
  final _id = const Uuid().v4();
  final _prenom = TextEditingController();
  final _nom = TextEditingController();
  final _telephone = TextEditingController();
  final _permis = TextEditingController();
  final _vehicule = SaisieVehicule();
  DateTime? _delivreLe;
  DateTime? _expireLe;
  DateTime? _naissance;
  bool _avecVehicule = false;
  bool _tente = false;
  bool _envoi = false;
  String? _erreurServeur;

  @override
  void dispose() {
    for (final c in [_prenom, _nom, _telephone, _permis]) {
      c.dispose();
    }
    _vehicule.liberer();
    super.dispose();
  }

  Future<void> _enregistrer() async {
    setState(() {
      _tente = true;
      _erreurServeur = null;
    });
    final champs = _formulaire.currentState!.validate();
    final vehicule = _avecVehicule ? _vehicule.lire() : null;
    if (!champs || _delivreLe == null || _expireLe == null || (_avecVehicule && vehicule == null)) return;
    setState(() => _envoi = true);
    try {
      final id = await widget.repository
          .ajouter(NouveauChauffeur(
            id: _id,
            prenom: Saisies.nettoyer(_prenom.text),
            nom: Saisies.nettoyer(_nom.text),
            telephone: _telephone.text.replaceAll(' ', ''),
            numeroPermis: Saisies.nettoyer(_permis.text),
            permisDelivreLe: _delivreLe!,
            permisExpireLe: _expireLe!,
            dateNaissance: _naissance,
            vehicule: vehicule,
          ))
          .ouEchec();
      if (mounted) Navigator.pop(context, id);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreurServeur = f.message;
        });
      }
    }
  }

  Widget _date(Key cle, String libelle, DateTime? valeur, Future<void> Function() choisir, {bool facultatif = false}) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final manquant = _tente && !facultatif && valeur == null;
    return Material(
      color: scheme.surfaceContainerLow,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(rayonChampPremium),
        side: BorderSide(color: manquant ? scheme.error : scheme.outlineVariant.withValues(alpha: 0.5)),
      ),
      child: InkWell(
        key: cle,
        borderRadius: BorderRadius.circular(rayonChampPremium),
        onTap: choisir,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
          child: Row(children: [
            Icon(Icons.event_rounded, color: manquant ? scheme.error : scheme.onSurfaceVariant),
            const SizedBox(width: 10),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(facultatif ? '$libelle (facultatif)' : libelle,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.labelSmall?.copyWith(color: manquant ? scheme.error : scheme.onSurfaceVariant)),
                Text(valeur == null ? (manquant ? 'À choisir' : 'Choisir') : date(valeur),
                    style: theme.textTheme.bodyMedium?.copyWith(
                        fontWeight: valeur == null ? FontWeight.w500 : FontWeight.w700,
                        color: manquant ? scheme.error : null)),
              ]),
            ),
          ]),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final aujourdhui = DateTime.now();
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    InputDecoration deco(String libelle, IconData icone, {String? hint, String? aide}) =>
        decorationChampPremium(context, icone: icone, hint: hint, aide: aide).copyWith(labelText: libelle);
    return PageFormulaireGestion(
      occupe: _envoi,
      icone: Icons.person_add_alt_1_rounded,
      titre: 'Ajouter un chauffeur',
      sousTitre: 'Dossier validé d\'office : le profil est créé chez Yango dans la foulée',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-ajouter-chauffeur'),
          libelle: 'Ajouter et créer chez Yango',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _enregistrer,
        ),
      ],
      child: Form(
        key: _formulaire,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const EtapeDialogue(numero: 1, titre: 'Identité'),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: TextFormField(
                key: const Key('ajout-nom'),
                controller: _nom,
                textCapitalization: TextCapitalization.words,
                inputFormatters: Saisies.nom,
                decoration: deco('Nom', Icons.badge_outlined),
                validator: Saisies.validerNom,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: TextFormField(
                key: const Key('ajout-prenom'),
                controller: _prenom,
                textCapitalization: TextCapitalization.words,
                inputFormatters: Saisies.nom,
                decoration: deco('Prénom', Icons.person_outline_rounded),
                validator: Saisies.validerNom,
              ),
            ),
          ]),
          const SizedBox(height: 12),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: TextFormField(
                key: const Key('ajout-telephone'),
                controller: _telephone,
                keyboardType: TextInputType.phone,
                inputFormatters: [FormateurTelephone()],
                decoration: deco('Téléphone', Icons.phone_iphone_rounded, hint: '07 00 00 00 00',
                    aide: 'Le chauffeur se connectera avec ce numéro'),
                validator: (v) => (v ?? '').replaceAll(' ', '').length != 10 ? 'Numéro à 10 chiffres' : null,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _date(const Key('ajout-naissance'), 'Date de naissance', _naissance, () async {
                final d = await choisirDate(context,
                    titre: 'Date de naissance',
                    initiale: _naissance ?? DateTime(aujourdhui.year - 30),
                    premiere: DateTime(1940),
                    derniere: DateTime(aujourdhui.year - 18));
                if (d != null) setState(() => _naissance = d);
              }, facultatif: true),
            ),
          ]),
          const EtapeDialogue(numero: 2, titre: 'Permis de conduire', detail: 'sert de pièce d\'identité'),
          TextFormField(
            key: const Key('ajout-permis'),
            controller: _permis,
            textCapitalization: TextCapitalization.characters,
            inputFormatters: Saisies.document,
            decoration: deco('Numéro du permis', Icons.credit_card_rounded),
            validator: Saisies.validerDocument,
          ),
          const SizedBox(height: 12),
          Row(children: [
            Expanded(
              child: _date(const Key('ajout-delivrance'), 'Délivré le', _delivreLe, () async {
                final d = await choisirDate(context,
                    titre: 'Délivré le',
                    initiale: _delivreLe ?? DateTime(aujourdhui.year - 2),
                    premiere: DateTime(1970),
                    derniere: aujourdhui);
                if (d != null) setState(() => _delivreLe = d);
              }),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _date(const Key('ajout-expiration'), 'Expire le', _expireLe, () async {
                final d = await choisirDate(context,
                    titre: 'Expire le',
                    initiale: _expireLe ?? DateTime(aujourdhui.year + 2),
                    premiere: aujourdhui,
                    derniere: DateTime(aujourdhui.year + 20));
                if (d != null) setState(() => _expireLe = d);
              }),
            ),
          ]),
          const EtapeDialogue(numero: 3, titre: 'Véhicule', detail: 'facultatif'),
          Container(
            padding: const EdgeInsets.fromLTRB(14, 6, 8, 6),
            decoration: BoxDecoration(color: scheme.surfaceContainerLow, borderRadius: BorderRadius.circular(14)),
            child: Row(children: [
              Icon(Icons.directions_car_rounded, color: scheme.onSurfaceVariant),
              const SizedBox(width: 12),
              Expanded(
                child: Text('Le chauffeur apporte son véhicule',
                    style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w700)),
              ),
              Switch(
                key: const Key('ajout-avec-vehicule'),
                value: _avecVehicule,
                onChanged: (v) => setState(() => _avecVehicule = v),
              ),
            ]),
          ),
          AnimatedSize(
            duration: const Duration(milliseconds: 200),
            alignment: Alignment.topCenter,
            child: _avecVehicule
                ? Padding(
                    padding: const EdgeInsets.only(top: 14),
                    child: ChampsVehicule(saisie: _vehicule, tente: _tente, onChanged: () => setState(() {})),
                  )
                : const SizedBox(width: double.infinity),
          ),
          const SizedBox(height: 14),
          const NoteDialogue('Sans prospecteur, aucune commission n\'est due. La photo du permis n\'est pas exigée : '
              'vous avez vu l\'original. L\'ajout est tracé à votre nom.'),
          if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
        ]),
      ),
    );
  }
}
