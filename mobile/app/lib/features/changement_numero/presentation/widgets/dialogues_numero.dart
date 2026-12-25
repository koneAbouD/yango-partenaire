import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/numero_a_verifier.dart';
import '../../domain/repositories/changement_numero_repository.dart';

/// Vérification d'un changement de numéro (ADR 0037) : issue de l'appel à l'ancien numéro, puis numéro dicté par le
/// chauffeur. Le numéro de la demande n'est jamais montré : le serveur compare. Renvoie `true` si accepté.
Future<bool> verifierNumero(BuildContext context, ChangementNumeroRepository depot, NumeroAVerifier numero) =>
    _ouvrir(context, _Verification(depot: depot, numero: numero),
        'Numéro de ${numero.nom} changé. Il doit se reconnecter avec le nouveau.');

/// Refus motivé ; le motif est montré au chauffeur.
Future<bool> refuserNumero(BuildContext context, ChangementNumeroRepository depot, NumeroAVerifier numero) =>
    _ouvrir(context, _Refus(depot: depot, numero: numero), 'Demande refusée.');

/// Crée la demande d'un chauffeur qui n'a plus accès à l'application ; elle reste à vérifier.
Future<bool> demanderNumeroPour(BuildContext context, ChangementNumeroRepository depot,
        {required String chauffeurId, required String nom, String? actuel}) =>
    _ouvrir(context, _Creation(depot: depot, chauffeurId: chauffeurId, nom: nom, actuel: actuel),
        'Demande créée. Vérifiez-la maintenant par téléphone dans « Numéros ».');

Future<bool> _ouvrir(BuildContext context, Widget dialogue, String succes) async {
  final ok = await showDialog<bool>(context: context, barrierDismissible: false, builder: (_) => dialogue);
  if (ok == true && context.mounted) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(succes)));
  }
  return ok == true;
}

/// Envoi commun : bouton occupé, erreur du serveur montrée dans la fenêtre.
mixin _Envoi<T extends StatefulWidget> on State<T> {
  bool envoi = false;
  String? erreur;

  Future<void> envoyer(Future<void> Function() action) async {
    setState(() {
      envoi = true;
      erreur = null;
    });
    try {
      await action();
      if (mounted) Navigator.pop(context, true);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          envoi = false;
          erreur = f.message;
        });
      }
    }
  }

  Widget get annuler =>
      TextButton(onPressed: envoi ? null : () => Navigator.pop(context, false), child: const Text('Annuler'));
}

/// Motif : 200 caractères au plus, comme côté serveur.
final _filtreMotif = [...Saisies.texteLibre, LengthLimitingTextInputFormatter(200)];

class _Verification extends StatefulWidget {
  const _Verification({required this.depot, required this.numero});

  final ChangementNumeroRepository depot;
  final NumeroAVerifier numero;

  @override
  State<_Verification> createState() => _VerificationState();
}

class _VerificationState extends State<_Verification> with _Envoi {
  bool? _confirme;
  bool _identite = false;
  final _motif = TextEditingController();
  final _dicte = TextEditingController();

  @override
  void dispose() {
    _motif.dispose();
    _dicte.dispose();
    super.dispose();
  }

  bool get _complet {
    final appel = _confirme == true || (_confirme == false && _identite && _motif.text.trim().isNotEmpty);
    return appel && chiffresTelephone(_dicte.text).length == FormateurTelephone.chiffres;
  }

  @override
  Widget build(BuildContext context) {
    final n = widget.numero;
    return DialogueGestion(
      icone: Icons.phone_in_talk_rounded,
      titre: 'Vérifier le changement',
      sousTitre: n.nom,
      actions: [
        annuler,
        BoutonDialogue(
          key: const Key('bouton-accepter-numero'),
          libelle: 'Accepter',
          icone: Icons.check_rounded,
          occupe: envoi,
          onPressed: !_complet
              ? null
              : () => envoyer(() => widget.depot
                  .accepter(
                      n.id,
                      VerificationNumero(
                        ancienConfirme: _confirme!,
                        identiteVerifiee: _confirme == false && _identite,
                        motif: _confirme == false ? Saisies.nettoyer(_motif.text) : null,
                        numeroDicte: chiffresTelephone(_dicte.text),
                      ))
                  .ouEchec()),
        ),
      ],
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        EtapeDialogue(numero: 1, titre: 'Appelez l\'ancien numéro : ${telephoneAffiche(n.ancienTelephone)}'),
        _Choix(
          key: const Key('ancien-confirme'),
          choisi: _confirme == true,
          icone: Icons.check_circle_outline_rounded,
          titre: 'Il a répondu et confirme la demande',
          onTap: envoi ? null : () => setState(() => _confirme = true),
        ),
        const SizedBox(height: 8),
        _Choix(
          key: const Key('ancien-injoignable'),
          choisi: _confirme == false,
          icone: Icons.phone_missed_rounded,
          titre: 'Injoignable (numéro perdu, coupé)',
          onTap: envoi ? null : () => setState(() => _confirme = false),
        ),
        if (_confirme == false) ...[
          const SizedBox(height: 4),
          CheckboxListTile(
            key: const Key('identite-verifiee'),
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            value: _identite,
            onChanged: envoi ? null : (v) => setState(() => _identite = v ?? false),
            title: Text('Permis et date de naissance donnés, identiques à sa fiche (« Modifier »)',
                style: Theme.of(context).textTheme.bodyMedium),
          ),
          TextField(
            key: const Key('motif-injoignable'),
            controller: _motif,
            inputFormatters: _filtreMotif,
            decoration: decorationChampPremium(context, icone: Icons.notes_rounded, hint: 'Ex. : puce perdue le 12')
                .copyWith(labelText: 'Motif'),
            onChanged: (_) => setState(() {}),
          ),
        ],
        const EtapeDialogue(numero: 2, titre: 'Il vous rappelle depuis le nouveau numéro'),
        TextField(
          key: const Key('numero-dicte'),
          controller: _dicte,
          keyboardType: TextInputType.phone,
          inputFormatters: [FormateurTelephone()],
          decoration: decorationChampPremium(context,
                  icone: Icons.phone_iphone_rounded,
                  hint: '07 00 00 00 00',
                  aide: 'Celui qui s\'affiche sur votre téléphone ; il est comparé à la demande')
              .copyWith(labelText: 'Numéro dicté'),
          onChanged: (_) => setState(() {}),
        ),
        const SizedBox(height: 14),
        NoteDialogue([
          'Changé chez Yango puis ici. Ses téléphones seront déconnectés et ses recharges bloquées 24 heures.',
          if (n.prospecteur) 'Son compte prospecteur suivra le nouveau numéro.',
          if (n.essaisRestants <= 2)
            n.essaisRestants == 1
                ? 'Dernier essai : un numéro différent refusera la demande.'
                : '${n.essaisRestants} essais restants avant refus automatique.',
        ].join(' ')),
        if (erreur != null) ...[const SizedBox(height: 12), ErreurDialogue(erreur!)],
      ]),
    );
  }
}

/// Option exclusive, sur toute la largeur.
class _Choix extends StatelessWidget {
  const _Choix({super.key, required this.choisi, required this.icone, required this.titre, this.onTap});

  final bool choisi;
  final IconData icone;
  final String titre;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Semantics(
      selected: choisi,
      button: true,
      child: Material(
        color: choisi ? scheme.primaryContainer : scheme.surfaceContainerLow,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(rayonChampPremium),
          side: BorderSide(
              color: choisi ? scheme.primary : scheme.outlineVariant.withValues(alpha: 0.5), width: choisi ? 1.5 : 1),
        ),
        child: InkWell(
          borderRadius: BorderRadius.circular(rayonChampPremium),
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 13),
            child: Row(children: [
              Icon(icone, size: 20, color: choisi ? scheme.onPrimaryContainer : scheme.onSurfaceVariant),
              const SizedBox(width: 10),
              Expanded(child: Text(titre, style: const TextStyle(fontWeight: FontWeight.w600))),
              if (choisi) Icon(Icons.check_rounded, size: 20, color: scheme.onPrimaryContainer),
            ]),
          ),
        ),
      ),
    );
  }
}

class _Refus extends StatefulWidget {
  const _Refus({required this.depot, required this.numero});

  final ChangementNumeroRepository depot;
  final NumeroAVerifier numero;

  @override
  State<_Refus> createState() => _RefusState();
}

class _RefusState extends State<_Refus> with _Envoi {
  final _motif = TextEditingController();

  @override
  void dispose() {
    _motif.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => DialogueGestion(
        icone: Icons.block_rounded,
        alerte: true,
        titre: 'Refuser le changement',
        sousTitre: widget.numero.nom,
        actions: [
          annuler,
          BoutonDialogue(
            key: const Key('bouton-refuser-numero'),
            libelle: 'Refuser',
            icone: Icons.block_rounded,
            occupe: envoi,
            onPressed: _motif.text.trim().isEmpty
                ? null
                : () => envoyer(
                    () => widget.depot.refuser(widget.numero.id, Saisies.nettoyer(_motif.text)).ouEchec()),
          ),
        ],
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          TextField(
            key: const Key('motif-refus-numero'),
            controller: _motif,
            autofocus: true,
            inputFormatters: _filtreMotif,
            decoration: decorationChampPremium(context, icone: Icons.notes_rounded, aide: 'Montré au chauffeur')
                .copyWith(labelText: 'Motif du refus'),
            onChanged: (_) => setState(() {}),
          ),
          const SizedBox(height: 14),
          const NoteDialogue('Le numéro du chauffeur ne change pas. S\'il n\'a rien demandé, son code d\'accès est '
              'peut-être connu de quelqu\'un : demandez-lui de le changer.'),
          if (erreur != null) ...[const SizedBox(height: 12), ErreurDialogue(erreur!)],
        ]),
      );
}

class _Creation extends StatefulWidget {
  const _Creation({required this.depot, required this.chauffeurId, required this.nom, this.actuel});

  final ChangementNumeroRepository depot;
  final String chauffeurId;
  final String nom;
  final String? actuel;

  @override
  State<_Creation> createState() => _CreationState();
}

class _CreationState extends State<_Creation> with _Envoi {
  final _numero = TextEditingController();
  final _confirmation = TextEditingController();

  @override
  void dispose() {
    _numero.dispose();
    _confirmation.dispose();
    super.dispose();
  }

  bool get _complet =>
      chiffresTelephone(_numero.text).length == FormateurTelephone.chiffres && _numero.text == _confirmation.text;

  Widget _champ(Key cle, String libelle, TextEditingController c, {String? erreurChamp}) => TextField(
        key: cle,
        controller: c,
        keyboardType: TextInputType.phone,
        inputFormatters: [FormateurTelephone()],
        decoration: decorationChampPremium(context,
                icone: Icons.phone_iphone_rounded, hint: '07 00 00 00 00', erreur: erreurChamp)
            .copyWith(labelText: libelle),
        onChanged: (_) => setState(() {}),
      );

  @override
  Widget build(BuildContext context) => DialogueGestion(
        icone: Icons.phone_iphone_rounded,
        titre: 'Changer de numéro',
        sousTitre: widget.nom,
        actions: [
          annuler,
          BoutonDialogue(
            key: const Key('bouton-creer-demande-numero'),
            libelle: 'Créer la demande',
            icone: Icons.check_rounded,
            occupe: envoi,
            onPressed: !_complet
                ? null
                : () => envoyer(() =>
                    widget.depot.creerPour(widget.chauffeurId, chiffresTelephone(_numero.text)).ouEchec()),
          ),
        ],
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          if (widget.actuel != null) ...[
            ResumeGestion(lignes: [('Numéro actuel', telephoneAffiche(widget.actuel))]),
            const SizedBox(height: 14),
          ],
          _champ(const Key('gestion-nouveau-numero'), 'Nouveau numéro', _numero),
          const SizedBox(height: 12),
          _champ(const Key('gestion-confirmation-numero'), 'Une deuxième fois', _confirmation,
              erreurChamp: _confirmation.text.length == _numero.text.length &&
                      _confirmation.text.isNotEmpty &&
                      _confirmation.text != _numero.text
                  ? 'Les deux numéros sont différents'
                  : null),
          const SizedBox(height: 14),
          const NoteDialogue('Pour un chauffeur qui n\'a plus accès à l\'application. Rien ne change avant la '
              'vérification par téléphone, faite par une autre personne (sauf administrateur).'),
          if (erreur != null) ...[const SizedBox(height: 12), ErreurDialogue(erreur!)],
        ]),
      );
}
