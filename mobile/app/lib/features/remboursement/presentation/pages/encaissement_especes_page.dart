import 'package:flutter/material.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/network/api_client.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/repositories/remboursement_repository.dart';

/// Encaissement en espèces d'une dette (back-office). Le montant ne peut dépasser la dette restante (le serveur
/// refuse le trop-perçu) ; la clé d'idempotence est fixée à l'ouverture : un double clic n'encaisse qu'une fois.
/// Renvoie `true` si l'encaissement a été enregistré.
Future<bool> encaisserEspeces(BuildContext context, RemboursementRepository repository, String chauffeurId,
    int resteDu, {String? nom}) async {
  final encaisse = await ouvrirPageFormulaire<int>(
    context,
    (_) => _Encaissement(repository: repository, chauffeurId: chauffeurId, resteDu: resteDu, nom: nom),
  );
  if (encaisse == null || !context.mounted) return false;
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('${fcfa(encaisse)} encaissés')));
  return true;
}

class _Encaissement extends StatefulWidget {
  const _Encaissement({required this.repository, required this.chauffeurId, required this.resteDu, this.nom});

  final RemboursementRepository repository;
  final String chauffeurId;
  final int resteDu;
  final String? nom;

  @override
  State<_Encaissement> createState() => _EncaissementState();
}

class _EncaissementState extends State<_Encaissement> {
  late final _montant = TextEditingController(text: ChampMontant.grouper(widget.resteDu));
  final _reference = TextEditingController();
  final _cle = ApiClient.nouvelleCle();
  bool _envoi = false;
  bool _tente = false;
  String? _erreurServeur;

  @override
  void dispose() {
    _montant.dispose();
    _reference.dispose();
    super.dispose();
  }

  String? get _erreurMontant {
    final m = montantSaisi(_montant);
    if (m == null || m <= 0) return _tente ? 'Saisissez le montant reçu' : null;
    if (m > widget.resteDu) return 'Au plus ${fcfa(widget.resteDu)} : la dette restante';
    return null;
  }

  String? get _erreurReference => Saisies.validerReference(_reference.text);

  bool get _valide => _erreurMontant == null && montantSaisi(_montant) != null && _erreurReference == null;

  Future<void> _encaisser() async {
    setState(() {
      _tente = true;
      _erreurServeur = null;
    });
    if (!_valide) return;
    final montant = montantSaisi(_montant)!;
    final reference = Saisies.nettoyer(_reference.text);
    setState(() => _envoi = true);
    try {
      await widget.repository
          .encaisserEspeces(widget.chauffeurId, montant, reference: reference.isEmpty ? null : reference, cle: _cle)
          .ouEchec();
      if (mounted) Navigator.pop(context, montant);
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
    final m = montantSaisi(_montant) ?? 0;
    final reste = (widget.resteDu - m).clamp(0, widget.resteDu);
    return PageFormulaireGestion(
      occupe: _envoi,
      largeur: 640,
      icone: Icons.payments_outlined,
      titre: 'Encaisser en espèces',
      sousTitre: widget.nom == null ? 'Remboursement remis en main propre' : 'Remboursement de ${widget.nom}',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-encaisser'),
          libelle: m > 0 ? 'Encaisser ${fcfa(m)}' : 'Encaisser',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _encaisser,
        ),
      ],
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        ResumeGestion(lignes: [
          ('Dette restante', fcfa(widget.resteDu)),
          if (m > 0 && m <= widget.resteDu) ('Restera après encaissement', fcfa(reste)),
        ]),
        const SizedBox(height: 16),
        ChampMontant(
          controleur: _montant,
          cle: const Key('champ-montant-encaissement'),
          erreur: _erreurMontant,
          rapides: [
            ('Tout le reste', widget.resteDu),
            if (widget.resteDu > 2000) ('Moitié', (widget.resteDu / 2).round()),
            for (final v in const [1000, 2000, 5000])
              if (v < widget.resteDu) (fcfa(v), v),
          ],
          onChanged: () => setState(() => _erreurServeur = null),
        ),
        const SizedBox(height: 16),
        TextField(
          key: const Key('champ-reference-encaissement'),
          controller: _reference,
          inputFormatters: Saisies.reference,
          textCapitalization: TextCapitalization.characters,
          decoration: decorationChampPremium(context,
                  hint: 'Ex. REC-0457', icone: Icons.receipt_long_outlined, erreur: _tente ? _erreurReference : null)
              .copyWith(labelText: 'N° de reçu (facultatif)'),
          onChanged: (_) => setState(() {}),
          onSubmitted: (_) => _encaisser(),
        ),
        if (_erreurServeur != null) ...[
          const SizedBox(height: 12),
          ErreurDialogue(_erreurServeur!),
        ],
      ]),
    );
  }
}
