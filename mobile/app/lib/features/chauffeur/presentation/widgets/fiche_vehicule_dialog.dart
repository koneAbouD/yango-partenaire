import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/repositories/chauffeur_repository.dart';
import 'champs_vehicule.dart';

/// Fiche d'un véhicule du parc (ADR 0031) : détail lu chez Yango, chauffeurs liés et, si [peutModifier],
/// modification. Renvoie `true` si le véhicule a été modifié.
Future<bool> ouvrirFicheVehicule(BuildContext context, ChauffeurRepository repository, String yangoCarId,
    {required bool peutModifier}) async {
  final modifie = await showDialog<bool>(
    context: context,
    barrierDismissible: false,
    builder: (_) => _FicheVehicule(repository: repository, yangoCarId: yangoCarId, peutModifier: peutModifier),
  );
  return modifie ?? false;
}

class _FicheVehicule extends StatefulWidget {
  const _FicheVehicule({required this.repository, required this.yangoCarId, required this.peutModifier});

  final ChauffeurRepository repository;
  final String yangoCarId;
  final bool peutModifier;

  @override
  State<_FicheVehicule> createState() => _FicheVehiculeState();
}

class _FicheVehiculeState extends State<_FicheVehicule> {
  final _formulaire = GlobalKey<FormState>();
  final _saisie = SaisieVehicule();
  FicheVehicule? _fiche;
  String? _erreurLecture;
  bool _edition = false;
  String? _statut;
  bool _envoi = false;
  bool _modifie = false;
  String? _erreurServeur;

  @override
  void initState() {
    super.initState();
    _lire();
  }

  @override
  void dispose() {
    _saisie.liberer();
    super.dispose();
  }

  Future<void> _lire() async {
    setState(() => _erreurLecture = null);
    final resultat = await widget.repository.ficheVehicule(widget.yangoCarId);
    if (!mounted) return;
    setState(() => resultat.match((f) => _erreurLecture = f.message, (fiche) => _fiche = fiche));
  }

  void _modifier() {
    final f = _fiche!;
    _saisie.marque.text = f.marque ?? '';
    _saisie.modele.text = f.modele ?? '';
    _saisie.annee.text = f.annee?.toString() ?? '';
    _saisie.plaque.text = f.immatriculation;
    _saisie.couleur = f.couleur;
    _saisie.boite = f.boite;
    _statut = statutsVehiculeModifiables.contains(f.statut) ? f.statut : null;
    setState(() {
      _edition = true;
      _erreurServeur = null;
    });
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
      final fiche = await widget.repository.modifierVehicule(widget.yangoCarId, modification).ouEchec();
      if (!mounted) return;
      setState(() {
        _fiche = fiche;
        _edition = false;
        _envoi = false;
        _modifie = true;
      });
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Véhicule ${fiche.immatriculation} modifié')));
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
    final fiche = _fiche;
    return DialogueGestion(
      icone: Icons.directions_car_rounded,
      titre: _edition ? 'Modifier le véhicule' : (fiche?.immatriculation ?? 'Véhicule'),
      sousTitre: _edition ? fiche?.immatriculation : (fiche == null || fiche.libelle.isEmpty ? null : fiche.libelle),
      largeur: _edition ? 640 : 520,
      actions: _edition
          ? [
              TextButton(
                  onPressed: _envoi ? null : () => setState(() => _edition = false), child: const Text('Annuler')),
              BoutonDialogue(
                key: const Key('bouton-enregistrer-vehicule'),
                libelle: 'Enregistrer',
                icone: Icons.check_rounded,
                occupe: _envoi,
                onPressed: _enregistrer,
              ),
            ]
          : [
              TextButton(onPressed: () => Navigator.pop(context, _modifie), child: const Text('Fermer')),
              if (widget.peutModifier && fiche != null)
                BoutonDialogue(
                  key: const Key('bouton-modifier-vehicule'),
                  libelle: 'Modifier',
                  icone: Icons.edit_outlined,
                  onPressed: fiche.aJour ? _modifier : null,
                ),
            ],
      child: _erreurLecture != null
          ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              ErreurDialogue(_erreurLecture!),
              const SizedBox(height: 8),
              Align(
                  alignment: Alignment.centerLeft,
                  child: TextButton.icon(
                      onPressed: _lire, icon: const Icon(Icons.refresh_rounded), label: const Text('Réessayer'))),
            ])
          : fiche == null
              ? const Padding(padding: EdgeInsets.all(24), child: Center(child: CircularProgressIndicator()))
              : _edition
                  ? _formulaireModification()
                  : _detail(fiche),
    );
  }

  Widget _detail(FicheVehicule f) => Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        ResumeGestion(lignes: [
          ('Plaque', f.immatriculation.isEmpty ? '—' : f.immatriculation),
          ('Marque et modèle', f.libelle.isEmpty ? '—' : f.libelle),
          ('Année', f.annee?.toString() ?? '—'),
          ('Couleur', f.couleurLibelle ?? '—'),
          ('Boîte de vitesses', f.boite?.libelle ?? '—'),
          ('Statut Yango', statutsVehicule[f.statut] ?? f.statut ?? '—'),
          if (f.indicatif != null) ('Indicatif', f.indicatif!),
        ]),
        const SizedBox(height: 12),
        NoteDialogue(f.conducteurs.isEmpty
            ? 'Aucun chauffeur lié à ce véhicule.'
            : 'Chauffeur${f.conducteurs.length > 1 ? 's' : ''} : ${f.conducteurs.join(', ')}'),
        if (!f.aJour) ...[
          const SizedBox(height: 12),
          const ErreurDialogue('Yango ne répond pas : fiche tirée de la copie locale du parc, modification '
              'indisponible pour le moment.'),
        ],
      ]);

  Widget _formulaireModification() => Form(
        key: _formulaire,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          ChampsVehicule(saisie: _saisie, tente: false, onChanged: () => setState(() {})),
          const SizedBox(height: 14),
          Text('Statut chez Yango',
              style: Theme.of(context).textTheme.labelLarge?.copyWith(
                  fontWeight: FontWeight.w700, color: Theme.of(context).colorScheme.onSurfaceVariant)),
          const SizedBox(height: 8),
          ChoixPastilles<String?>(
            options: [for (final s in statutsVehiculeModifiables) (s, statutsVehicule[s]!)],
            selection: _statut,
            onChanged: (s) => setState(() => _statut = s),
          ),
          const SizedBox(height: 14),
          const NoteDialogue('Modifié chez Yango puis ici, sans délai. Les champs inchangés ne sont pas renvoyés ; '
              'une plaque déjà portée par un autre véhicule est refusée.'),
          if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
        ]),
      );
}
