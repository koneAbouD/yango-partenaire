import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/network/api_client.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../situation/domain/entities/situation_chauffeur.dart';
import '../../domain/repositories/avance_repository.dart';

/// Avance saisie par le back-office pour un chauffeur (au guichet, au téléphone). Le montant est borné par le crédit
/// disponible ; la clé d'idempotence est fixée à l'ouverture. Renvoie `true` si l'avance a été enregistrée.
Future<bool> saisirAvance(BuildContext context, AvanceRepository repository, String chauffeurId,
    SituationChauffeur situation, {String? nom}) async {
  final montant = await ouvrirPageFormulaire<int>(
    context,
    (_) => _SaisieAvance(repository: repository, chauffeurId: chauffeurId, situation: situation, nom: nom),
  );
  if (montant == null || !context.mounted) return false;
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Avance de ${fcfa(montant)} enregistrée')));
  return true;
}

class _SaisieAvance extends StatefulWidget {
  const _SaisieAvance({required this.repository, required this.chauffeurId, required this.situation, this.nom});

  final AvanceRepository repository;
  final String chauffeurId;
  final SituationChauffeur situation;
  final String? nom;

  @override
  State<_SaisieAvance> createState() => _SaisieAvanceState();
}

class _SaisieAvanceState extends State<_SaisieAvance> {
  final _montant = TextEditingController();
  final _cle = ApiClient.nouvelleCle();
  bool _envoi = false;
  bool _tente = false;
  String? _erreurServeur;

  int get _disponible => widget.situation.creditDisponible;

  @override
  void dispose() {
    _montant.dispose();
    super.dispose();
  }

  String? get _erreurMontant {
    final m = montantSaisi(_montant);
    if (m == null || m <= 0) return _tente ? 'Saisissez le montant de l\'avance' : null;
    if (m > _disponible) return 'Au plus ${fcfa(_disponible)} : le crédit disponible';
    return null;
  }

  Future<void> _enregistrer() async {
    setState(() {
      _tente = true;
      _erreurServeur = null;
    });
    final m = montantSaisi(_montant);
    if (_erreurMontant != null || m == null) return;
    setState(() => _envoi = true);
    try {
      await widget.repository.demanderPour(widget.chauffeurId, m, cle: _cle).ouEchec();
      if (mounted) Navigator.pop(context, m);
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
    final s = widget.situation;
    final m = montantSaisi(_montant) ?? 0;
    return PageFormulaireGestion(
      occupe: _envoi,
      largeur: 640,
      icone: Icons.bolt_rounded,
      titre: 'Saisir une avance',
      sousTitre: widget.nom == null ? 'Recharge du solde Yango du chauffeur' : 'Pour ${widget.nom}',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-enregistrer-avance'),
          libelle: m > 0 ? 'Enregistrer ${fcfa(m)}' : 'Enregistrer',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _disponible <= 0 ? null : _enregistrer,
        ),
      ],
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        ResumeGestion(lignes: [
          ('Crédit disponible', fcfa(_disponible)),
          ('Encours actuel', fcfa(s.encours)),
          ('Plafond', fcfa(s.plafond)),
        ]),
        const SizedBox(height: 16),
        ChampMontant(
          controleur: _montant,
          cle: const Key('champ-montant-avance'),
          erreur: _erreurMontant,
          aide: _disponible <= 0 ? 'Aucun crédit disponible pour ce chauffeur' : null,
          rapides: [
            for (final v in const [2000, 5000, 10000, 20000])
              if (v <= _disponible) (fcfa(v), v),
            if (_disponible > 0) ('Tout le disponible', _disponible),
          ],
          onChanged: () => setState(() => _erreurServeur = null),
        ),
        const SizedBox(height: 12),
        Text(
          'L\'avance suit le circuit normal : validation selon le seuil, recharge chez Yango, échéances du niveau.',
          style: Theme.of(context).textTheme.bodySmall?.copyWith(color: Theme.of(context).colorScheme.onSurfaceVariant),
        ),
        if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
      ]),
    );
  }
}
