import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/repositories/chauffeur_repository.dart';
import 'champs_vehicule.dart';

/// Modification d'un véhicule du parc, chez Yango puis ici (ADR 0031) : formulaire prérempli, seuls les champs
/// changés sont retenus par le serveur. Renvoie la fiche à jour, ou `null` si l'on annule.
Future<FicheVehicule?> modifierVehicule(BuildContext context, ChauffeurRepository repository, FicheVehicule fiche) async {
  final modifiee = await showDialog<FicheVehicule>(
    context: context,
    barrierDismissible: false,
    builder: (_) => _ModificationVehicule(repository: repository, fiche: fiche),
  );
  if (modifiee == null || !context.mounted) return null;
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Véhicule ${modifiee.immatriculation} modifié')));
  return modifiee;
}

class _ModificationVehicule extends StatefulWidget {
  const _ModificationVehicule({required this.repository, required this.fiche});

  final ChauffeurRepository repository;
  final FicheVehicule fiche;

  @override
  State<_ModificationVehicule> createState() => _ModificationVehiculeState();
}

class _ModificationVehiculeState extends State<_ModificationVehicule> {
  final _formulaire = GlobalKey<FormState>();
  final _saisie = SaisieVehicule();
  String? _statut;
  bool _envoi = false;
  String? _erreurServeur;

  @override
  void initState() {
    super.initState();
    final f = widget.fiche;
    _saisie.marque.text = f.marque ?? '';
    _saisie.modele.text = f.modele ?? '';
    _saisie.annee.text = f.annee?.toString() ?? '';
    _saisie.plaque.text = f.immatriculation;
    _saisie.couleur = f.couleur;
    _saisie.boite = f.boite;
    _statut = statutsVehiculeModifiables.contains(f.statut) ? f.statut : null;
  }

  @override
  void dispose() {
    _saisie.liberer();
    super.dispose();
  }

  Future<void> _enregistrer() async {
    if (!_formulaire.currentState!.validate()) return;
    setState(() {
      _envoi = true;
      _erreurServeur = null;
    });
    final modification = ModificationVehicule(
      marque: Saisies.nettoyer(_saisie.marque.text),
      modele: Saisies.nettoyer(_saisie.modele.text),
      annee: int.tryParse(_saisie.annee.text.trim()),
      couleur: _saisie.couleur,
      immatriculation: Saisies.normaliserPlaque(_saisie.plaque.text),
      boite: _saisie.boite,
      statut: _statut,
    );
    try {
      final fiche = await widget.repository.modifierVehicule(widget.fiche.yangoCarId, modification).ouEchec();
      if (mounted) Navigator.pop(context, fiche);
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
    return DialogueGestion(
      icone: Icons.edit_rounded,
      titre: 'Modifier le véhicule',
      sousTitre: widget.fiche.immatriculation,
      largeur: 640,
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-enregistrer-vehicule'),
          libelle: 'Enregistrer',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _enregistrer,
        ),
      ],
      child: Form(
        key: _formulaire,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          ChampsVehicule(saisie: _saisie, tente: false, onChanged: () => setState(() {})),
          const SizedBox(height: 14),
          Text('Statut chez Yango',
              style: theme.textTheme.labelLarge
                  ?.copyWith(fontWeight: FontWeight.w700, color: theme.colorScheme.onSurfaceVariant)),
          const SizedBox(height: 8),
          ChoixPastilles<String?>(
            options: [for (final s in statutsVehiculeModifiables) (s, statutsVehicule[s]!)],
            selection: _statut,
            onChanged: (s) => setState(() => _statut = s),
          ),
          const SizedBox(height: 14),
          InformationsNonModifiables(lignes: [
            ('Identifiant Yango', widget.fiche.yangoCarId, null),
            if (widget.fiche.indicatif != null) ('Indicatif', widget.fiche.indicatif!, 'Dans le Control room de Yango'),
            ('Chauffeurs liés',
                widget.fiche.chauffeurs.isEmpty ? 'Aucun' : widget.fiche.chauffeurs.map((c) => c.nom).join(', '),
                '« Affecter un véhicule » sur la fiche du chauffeur'),
          ]),
          const SizedBox(height: 14),
          const NoteDialogue('Modifié chez Yango puis ici, sans délai. Les champs inchangés ne sont pas renvoyés ; '
              'une plaque déjà portée par un autre véhicule est refusée.'),
          if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
        ]),
      ),
    );
  }
}
