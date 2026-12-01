import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/repositories/chauffeur_repository.dart';
import '../widgets/champs_vehicule.dart';

/// Ajout d'un véhicule au parc Yango depuis le back-office (ADR 0023), lié tout de suite à un chauffeur si l'on en
/// choisit un (son véhicule actuel lui est alors retiré, comme lors d'un changement de véhicule).
Future<bool> ajouterVehicule(BuildContext context, ChauffeurRepository repository, {FicheChauffeur? chauffeur}) async {
  final plaque = await ouvrirPageFormulaire<String>(
    context,
    (_) => _AjoutVehicule(repository: repository, chauffeurInitial: chauffeur),
  );
  if (plaque == null || !context.mounted) return false;
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Véhicule $plaque ajouté au parc Yango')));
  return true;
}

class _AjoutVehicule extends StatefulWidget {
  const _AjoutVehicule({required this.repository, this.chauffeurInitial});

  final ChauffeurRepository repository;
  final FicheChauffeur? chauffeurInitial;

  @override
  State<_AjoutVehicule> createState() => _AjoutVehiculeState();
}

class _AjoutVehiculeState extends State<_AjoutVehicule> {
  final _formulaire = GlobalKey<FormState>();
  final _vehicule = SaisieVehicule();
  late FicheChauffeur? _chauffeur = widget.chauffeurInitial;
  bool _tente = false;
  bool _envoi = false;
  String? _erreurServeur;

  @override
  void dispose() {
    _vehicule.liberer();
    super.dispose();
  }

  static String _nom(FicheChauffeur c) => c.nomComplet.isEmpty ? (c.telephone ?? c.id) : c.nomComplet;

  Future<void> _enregistrer() async {
    setState(() {
      _tente = true;
      _erreurServeur = null;
    });
    final champs = _formulaire.currentState!.validate();
    final v = _vehicule.lire();
    if (!champs || v == null) return;
    setState(() => _envoi = true);
    try {
      final cree = await widget.repository.ajouterVehicule(v, chauffeurId: _chauffeur?.id).ouEchec();
      if (mounted) Navigator.pop(context, cree.immatriculation);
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
      icone: Icons.directions_car_rounded,
      titre: 'Ajouter un véhicule',
      sousTitre: 'Créé dans le parc Yango ; lié à un chauffeur si vous le choisissez',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-ajouter-vehicule'),
          libelle: _chauffeur == null ? 'Ajouter au parc' : 'Ajouter et lier',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _enregistrer,
        ),
      ],
      child: Form(
        key: _formulaire,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const EtapeDialogue(numero: 1, titre: 'Véhicule'),
          ChampsVehicule(saisie: _vehicule, tente: _tente, onChanged: () => setState(() {})),
          const EtapeDialogue(numero: 2, titre: 'Chauffeur', detail: 'facultatif'),
          if (_chauffeur != null)
            Container(
              padding: const EdgeInsets.fromLTRB(14, 8, 6, 8),
              decoration: BoxDecoration(
                  color: scheme.primaryContainer.withValues(alpha: 0.45), borderRadius: BorderRadius.circular(14)),
              child: Row(children: [
                Icon(Icons.person_rounded, color: scheme.onPrimaryContainer),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(_nom(_chauffeur!), style: const TextStyle(fontWeight: FontWeight.w800)),
                    Text('Son véhicule actuel lui sera retiré chez Yango',
                        style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                  ]),
                ),
                IconButton(
                  tooltip: 'Ne pas lier',
                  icon: const Icon(Icons.close_rounded),
                  onPressed: () => setState(() => _chauffeur = null),
                ),
              ]),
            )
          else
            Autocomplete<FicheChauffeur>(
              displayStringForOption: _nom,
              optionsBuilder: (saisie) async {
                final texte = saisie.text.trim();
                if (texte.length < 2) return const [];
                return (await widget.repository.rechercher(texte)).getOrElse((_) => const []);
              },
              onSelected: (c) => setState(() => _chauffeur = c),
              fieldViewBuilder: (context, controleur, focus, valider) => TextField(
                key: const Key('vehicule-chauffeur'),
                controller: controleur,
                focusNode: focus,
                decoration: decorationChampPremium(context,
                        icone: Icons.search_rounded, hint: 'Nom ou téléphone', aide: 'Laissez vide pour ne pas lier')
                    .copyWith(labelText: 'Lier à un chauffeur'),
              ),
              optionsViewBuilder: (context, choisir, options) => Align(
                alignment: Alignment.topLeft,
                child: Material(
                  elevation: 6,
                  borderRadius: BorderRadius.circular(14),
                  child: ConstrainedBox(
                    constraints: const BoxConstraints(maxHeight: 240, maxWidth: 560),
                    child: ListView(padding: const EdgeInsets.symmetric(vertical: 6), shrinkWrap: true, children: [
                      for (final c in options)
                        ListTile(
                          leading: const Icon(Icons.person_outline_rounded),
                          title: Text(_nom(c)),
                          subtitle: Text(c.telephone ?? ''),
                          onTap: () => choisir(c),
                        ),
                    ]),
                  ),
                ),
              ),
            ),
          const SizedBox(height: 14),
          const NoteDialogue('Une plaque déjà présente dans le parc est refusée : liez alors le véhicule depuis '
              'le changement de véhicule du chauffeur.'),
          if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
        ]),
      ),
    );
  }
}
