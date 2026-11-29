import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../vehicule/domain/entities/vehicule.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/entities/gestion_parc.dart';
import '../../domain/repositories/chauffeur_repository.dart';

/// Affecte un véhicule du parc au chauffeur, ou change le sien (ADR 0030) : recherche dans la copie du parc, choix,
/// confirmation, puis liaison chez Yango (l'ancien véhicule est détaché). Renvoie `true` si le véhicule a changé.
Future<bool> affecterVehicule(BuildContext context, ChauffeurRepository repository,
    {required FicheChauffeur chauffeur, Vehicule? actuel}) async {
  final lie = await showDialog<Vehicule>(
    context: context,
    barrierDismissible: false,
    builder: (_) => _AffectationVehicule(repository: repository, chauffeur: chauffeur, actuel: actuel),
  );
  if (lie == null || !context.mounted) return false;
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Véhicule ${lie.immatriculation ?? ''} lié')));
  return true;
}

class _AffectationVehicule extends StatefulWidget {
  const _AffectationVehicule({required this.repository, required this.chauffeur, this.actuel});

  final ChauffeurRepository repository;
  final FicheChauffeur chauffeur;
  final Vehicule? actuel;

  @override
  State<_AffectationVehicule> createState() => _AffectationVehiculeState();
}

class _AffectationVehiculeState extends State<_AffectationVehicule> {
  static const _delaiRecherche = Duration(milliseconds: 300);

  final _champ = TextEditingController();
  Timer? _minuteur;
  List<VehiculeParc>? _resultats;
  String? _erreurRecherche;
  int _requete = 0;

  VehiculeParc? _choisi;
  bool _envoi = false;
  String? _erreurServeur;

  bool get _changement => widget.actuel != null;

  @override
  void initState() {
    super.initState();
    _rechercher('');
  }

  @override
  void dispose() {
    _minuteur?.cancel();
    _champ.dispose();
    super.dispose();
  }

  void _saisie(String texte) {
    _minuteur?.cancel();
    _minuteur = Timer(_delaiRecherche, () => _rechercher(texte.trim()));
  }

  Future<void> _rechercher(String texte) async {
    final numero = ++_requete;
    final resultat = await widget.repository.vehicules(texte);
    if (!mounted || numero != _requete) return;
    setState(() => resultat.match(
          (f) => _erreurRecherche = f.message,
          (liste) {
            _erreurRecherche = null;
            _resultats = liste;
          },
        ));
  }

  bool _estActuel(VehiculeParc v) {
    final actuel = widget.actuel?.immatriculation;
    return actuel != null && Saisies.normaliserPlaque(actuel) == Saisies.normaliserPlaque(v.immatriculation);
  }

  Future<void> _confirmer() async {
    final v = _choisi!;
    setState(() {
      _envoi = true;
      _erreurServeur = null;
    });
    try {
      final lie = await widget.repository.affecterVehicule(widget.chauffeur.id, v.immatriculation).ouEchec();
      if (mounted) Navigator.pop(context, lie);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreurServeur = f.message;
        });
      }
    }
  }

  static String _titreVehicule(String? plaque, String? libelle) =>
      [plaque, libelle].where((t) => t != null && t.isNotEmpty).join(' · ');

  @override
  Widget build(BuildContext context) {
    final nom = widget.chauffeur.nomComplet.isEmpty ? (widget.chauffeur.telephone ?? '') : widget.chauffeur.nomComplet;
    final choisi = _choisi;
    return DialogueGestion(
      icone: Icons.directions_car_rounded,
      titre: _changement ? 'Changer de véhicule' : 'Affecter un véhicule',
      sousTitre: nom,
      largeur: 600,
      actions: choisi == null
          ? [TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler'))]
          : [
              TextButton(
                onPressed: _envoi ? null : () => setState(() => _choisi = null),
                child: const Text('Retour'),
              ),
              BoutonDialogue(
                key: const Key('bouton-confirmer-affectation'),
                libelle: 'Confirmer',
                icone: Icons.check_rounded,
                occupe: _envoi,
                onPressed: _confirmer,
              ),
            ],
      child: choisi == null ? _liste(context) : _confirmation(context, choisi),
    );
  }

  Widget _liste(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final resultats = _resultats;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      if (widget.actuel != null) ...[
        Text('Véhicule actuel : ${_titreVehicule(widget.actuel!.immatriculation, widget.actuel!.libelle)}',
            style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
        const SizedBox(height: 12),
      ],
      TextField(
        key: const Key('recherche-vehicule-affectation'),
        controller: _champ,
        autofocus: true,
        onChanged: _saisie,
        textInputAction: TextInputAction.search,
        inputFormatters: [
          FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '+./-]", unicode: true)),
          LengthLimitingTextInputFormatter(40),
        ],
        decoration: decorationChampPremium(context,
            icone: Icons.search_rounded, hint: 'Plaque (avec ou sans tirets), marque ou modèle'),
      ),
      const SizedBox(height: 12),
      if (_erreurRecherche != null)
        ErreurDialogue(_erreurRecherche!)
      else if (resultats == null)
        const Padding(padding: EdgeInsets.all(24), child: Center(child: CircularProgressIndicator()))
      else if (resultats.isEmpty)
        Padding(
          padding: const EdgeInsets.all(18),
          child: Text('Aucun véhicule du parc ne correspond', textAlign: TextAlign.center,
              style: TextStyle(color: scheme.onSurfaceVariant)),
        )
      else
        ConstrainedBox(
          constraints: const BoxConstraints(maxHeight: 360),
          child: ListView(shrinkWrap: true, children: [
            for (final v in resultats)
              ListTile(
                key: Key('vehicule-${v.yangoCarId}'),
                enabled: !_estActuel(v),
                leading: const Icon(Icons.directions_car_outlined),
                title: Text(_titreVehicule(v.immatriculation, v.libelle),
                    style: const TextStyle(fontWeight: FontWeight.w700)),
                subtitle: Text(_estActuel(v)
                    ? 'Véhicule actuel'
                    : v.conducteurs.isEmpty
                        ? 'Aucun chauffeur lié'
                        : 'Partagé avec ${v.conducteurs.join(', ')}'),
                trailing: const Icon(Icons.chevron_right_rounded),
                onTap: () => setState(() {
                  _choisi = v;
                  _erreurServeur = null;
                }),
              ),
          ]),
        ),
      const SizedBox(height: 12),
      const NoteDialogue('Absent de la liste ? Ajoutez-le au parc avec « Nouveau véhicule ».'),
    ]);
  }

  Widget _confirmation(BuildContext context, VehiculeParc v) {
    final actuel = widget.actuel;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      ResumeGestion(lignes: [
        if (actuel != null) ('Véhicule retiré', _titreVehicule(actuel.immatriculation, actuel.libelle)),
        ('Véhicule lié', _titreVehicule(v.immatriculation, v.libelle)),
      ]),
      if (v.conducteurs.isNotEmpty) ...[
        const SizedBox(height: 10),
        NoteDialogue('Déjà conduit par ${v.conducteurs.join(', ')} : le véhicule sera partagé, et ces chauffeurs '
            'en seront prévenus.'),
      ],
      const SizedBox(height: 14),
      NoteDialogue(actuel == null
          ? 'Le véhicule est lié au chauffeur chez Yango tout de suite ; il en est prévenu.'
          : 'L\'ancien véhicule est détaché chez Yango, puis le nouveau lié ; le chauffeur en est prévenu.'),
      if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
    ]);
  }
}
