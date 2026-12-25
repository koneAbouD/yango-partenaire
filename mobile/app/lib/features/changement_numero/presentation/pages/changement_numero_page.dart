import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../auth/presentation/providers/auth_controller.dart';
import '../../../auth/presentation/providers/etat_auth.dart';
import '../../../auth/presentation/widgets/marque_code.dart';
import '../../../../core/error/failure.dart';
import '../../domain/entities/demande_numero.dart';
import '../providers/changement_numero_providers.dart';

/// Changement de numéro (ADR 0037) : code d'accès, nouveau numéro saisi deux fois, puis suivi de la demande jusqu'à
/// la vérification par la gestion. Rien ne change avant son accord.
class ChangementNumeroPage extends ConsumerStatefulWidget {
  const ChangementNumeroPage({super.key});

  @override
  ConsumerState<ChangementNumeroPage> createState() => _ChangementNumeroPageState();
}

class _ChangementNumeroPageState extends ConsumerState<ChangementNumeroPage> {
  PreuveCode? _preuve;

  @override
  Widget build(BuildContext context) {
    final demande = ref.watch(maDemandeNumeroProvider);
    final preuve = _preuve;
    if (demande.hasValue) {
      final d = demande.value;
      if (d != null && d.ouverte) return _Suivi(d);
      if (preuve == null) return _SaisieCode(onPreuve: (p) => setState(() => _preuve = p));
      return _SaisieNumero(preuve: preuve, precedente: d);
    }
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de numéro'),
      body: Asynchrone(
        valeur: demande,
        reessayer: () => ref.invalidate(maDemandeNumeroProvider),
        donnees: (_) => const SizedBox.shrink(),
      ),
    );
  }
}

/// Le code d'accès est redemandé, même session ouverte : un téléphone laissé déverrouillé ne suffit pas.
class _SaisieCode extends ConsumerStatefulWidget {
  const _SaisieCode({required this.onPreuve});

  final ValueChanged<PreuveCode> onPreuve;

  @override
  ConsumerState<_SaisieCode> createState() => _SaisieCodeState();
}

class _SaisieCodeState extends ConsumerState<_SaisieCode> {
  String _saisie = '';
  String? _message;
  int _erreurs = 0;
  bool _occupe = false;

  Future<void> _chiffre(String chiffre) async {
    if (_occupe || _saisie.length >= PinService.codeLength) return;
    setState(() {
      _saisie += chiffre;
      _message = null;
    });
    if (_saisie.length < PinService.codeLength) return;
    setState(() => _occupe = true);
    final (issue, preuve) = await ref.read(authControllerProvider.notifier).prouverCode(_saisie);
    if (!mounted) return;
    if (preuve != null) return widget.onPreuve(preuve);
    setState(() {
      _occupe = false;
      _saisie = '';
      _erreurs++;
      _message = switch (issue) {
        CodeFaux(essaisRestants: 1) => 'Code incorrect. Dernier essai avant déconnexion.',
        CodeFaux(:final essaisRestants) => 'Code incorrect. $essaisRestants essais restants.',
        Patienter(:final duree) => 'Trop de tentatives. Réessayez dans ${duree.inSeconds + 1} s.',
        _ => 'Déconnectez-vous, reconnectez-vous, puis réessayez.',
      };
    });
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        body: PinLayout(
          theme: themeCode(context),
          brand: const MarqueCode(),
          title: 'Changer de numéro',
          prompt: 'Saisissez votre code d\'accès\npour confirmer que c\'est bien vous',
          length: PinService.codeLength,
          filled: _saisie.length,
          errorTick: _erreurs,
          message: _message,
          busy: _occupe,
          onDigit: _chiffre,
          onBackspace: () {
            if (_occupe || _saisie.isEmpty) return;
            setState(() => _saisie = _saisie.substring(0, _saisie.length - 1));
          },
          action: IconButton(
            tooltip: 'Annuler',
            icon: const Icon(Icons.close),
            onPressed: _occupe ? null : () => context.pop(),
          ),
        ),
      );
}

class _SaisieNumero extends ConsumerStatefulWidget {
  const _SaisieNumero({required this.preuve, this.precedente});

  final PreuveCode preuve;
  final DemandeNumero? precedente;

  @override
  ConsumerState<_SaisieNumero> createState() => _SaisieNumeroState();
}

class _SaisieNumeroState extends ConsumerState<_SaisieNumero> {
  final _nouveau = TextEditingController();
  final _confirmation = TextEditingController();
  bool _envoi = false;
  String? _erreurNouveau;
  String? _erreurConfirmation;
  String? _erreur;

  @override
  void dispose() {
    _nouveau.dispose();
    _confirmation.dispose();
    super.dispose();
  }

  Future<void> _envoyer() async {
    final numero = chiffresTelephone(_nouveau.text);
    final actuel = ref.read(sessionProvider).valueOrNull?.telephone;
    setState(() {
      _erreur = null;
      _erreurNouveau = numero.length != FormateurTelephone.chiffres
          ? 'Numéro à 10 chiffres attendu'
          : (actuel != null && numero == chiffresTelephone(actuel) ? 'C\'est déjà votre numéro' : null);
      _erreurConfirmation = _erreurNouveau == null && chiffresTelephone(_confirmation.text) != numero
          ? 'Les deux numéros ne sont pas identiques'
          : null;
    });
    if (_erreurNouveau != null || _erreurConfirmation != null) return;
    setState(() => _envoi = true);
    final resultat = await ref.read(changementNumeroRepositoryProvider).demander(numero,
        jetonAppareil: widget.preuve.jetonAppareil, appareilId: widget.preuve.appareilId);
    if (!mounted) return;
    resultat.match(
      (echec) => setState(() {
        _envoi = false;
        _erreur = echec.message;
      }),
      // La page passe d'elle-même au suivi.
      (_) => ref.invalidate(maDemandeNumeroProvider),
    );
  }

  Widget _champ(Key cle, String libelle, TextEditingController c, String? erreur, {bool premier = false}) {
    final theme = Theme.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(libelle, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
      const SizedBox(height: 8),
      TextField(
        key: cle,
        controller: c,
        autofocus: premier,
        enabled: !_envoi,
        keyboardType: TextInputType.phone,
        textInputAction: premier ? TextInputAction.next : TextInputAction.done,
        inputFormatters: [FormateurTelephone()],
        // Le numéro doit être tapé deux fois : le recopier garderait la faute de frappe.
        enableInteractiveSelection: premier,
        style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1.5),
        decoration: decorationChampPremium(context,
            icone: Icons.phone_iphone_rounded, hint: '07 00 00 00 00', erreur: erreur),
        onSubmitted: premier ? null : (_) => _envoi ? null : _envoyer(),
      ),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final telephone = ref.watch(sessionProvider).valueOrNull?.telephone;
    final p = widget.precedente;
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de numéro'),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
        children: [
          if (p != null && p.statut == StatutDemandeNumero.refusee) ...[
            _Encadre(
              key: const Key('refus-precedent'),
              icone: Icons.block_rounded,
              texte: 'Votre dernière demande a été refusée${p.motif == null ? '.' : ' : ${p.motif}'}',
              fond: scheme.errorContainer,
              encre: scheme.onErrorContainer,
            ),
            const SizedBox(height: 14),
          ] else if (p != null && p.statut == StatutDemandeNumero.expiree) ...[
            _Encadre(
              icone: Icons.timer_off_outlined,
              texte: 'Votre dernière demande a expiré sans réponse. Prévenez votre gestionnaire avant d\'en refaire une.',
              fond: scheme.surfaceContainerHigh,
              encre: scheme.onSurface,
            ),
            const SizedBox(height: 14),
          ],
          if (telephone != null) ...[
            const TitreSection('Numéro actuel'),
            CartePremium(
              child: Row(children: [
                const PastilleIcone(Icons.phone_iphone_rounded, taille: 44),
                const SizedBox(width: 14),
                Expanded(
                  child: Text(telephoneAffiche(telephone),
                      style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1)),
                ),
              ]),
            ),
            const SizedBox(height: 22),
          ],
          const TitreSection('Nouveau numéro'),
          CartePremium(
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              _champ(const Key('champ-nouveau-numero'), 'Nouveau numéro', _nouveau, _erreurNouveau, premier: true),
              const SizedBox(height: 16),
              _champ(const Key('champ-confirmation-numero'), 'Saisissez-le une deuxième fois', _confirmation,
                  _erreurConfirmation),
            ]),
          ),
          const SizedBox(height: 14),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Icon(Icons.info_outline_rounded, size: 18, color: scheme.onSurfaceVariant),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                'Votre gestionnaire vous appellera pour vérifier. Votre numéro changera aussi chez Yango. '
                'Ensuite, les recharges seront bloquées pendant 24 heures.',
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
              ),
            ),
          ]),
          if (_erreur != null) ...[
            const SizedBox(height: 14),
            _Encadre(
              key: const Key('erreur-numero'),
              icone: Icons.error_outline_rounded,
              texte: _erreur!,
              fond: scheme.errorContainer,
              encre: scheme.onErrorContainer,
            ),
          ],
          const SizedBox(height: 24),
          FilledButton(
            key: const Key('bouton-demander-numero'),
            onPressed: _envoi ? null : _envoyer,
            style: styleBoutonPrincipal(),
            child: contenuBouton(context, 'Envoyer la demande', icone: Icons.send_rounded, occupe: _envoi),
          ),
        ],
      ),
    );
  }
}

/// Demande en attente : ce qui va se passer, et l'annulation. Relue régulièrement : une fois le numéro changé, le
/// serveur ferme la session et l'application revient à la connexion.
class _Suivi extends ConsumerStatefulWidget {
  const _Suivi(this.demande);

  final DemandeNumero demande;

  static const intervalle = Duration(seconds: 20);

  @override
  ConsumerState<_Suivi> createState() => _SuiviState();
}

class _SuiviState extends ConsumerState<_Suivi> {
  late final Timer _relecture;
  bool _envoi = false;

  @override
  void initState() {
    super.initState();
    _relecture = Timer.periodic(_Suivi.intervalle, (_) => ref.invalidate(maDemandeNumeroProvider));
  }

  @override
  void dispose() {
    _relecture.cancel();
    super.dispose();
  }

  Future<void> _annuler() async {
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Annuler la demande ?'),
        content: const Text('Votre numéro actuel reste inchangé.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Garder')),
          FilledButton(
              key: const Key('bouton-confirmer-annulation'),
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Annuler la demande')),
        ],
      ),
    );
    if (confirme != true || !mounted) return;
    setState(() => _envoi = true);
    final ok = await executer(context, () => ref.read(changementNumeroRepositoryProvider).annuler().ouEchec(),
        succes: 'Demande annulée. Votre numéro ne change pas.');
    ref.invalidate(maDemandeNumeroProvider);
    if (!mounted) return;
    if (ok) return context.pop();
    setState(() => _envoi = false);
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final d = widget.demande;
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de numéro'),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(maDemandeNumeroProvider.future),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          children: [
            CarteVedette(
              child: Row(children: [
                Container(
                  width: 48,
                  height: 48,
                  decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
                  child: Icon(Icons.hourglass_top_rounded, color: scheme.primary),
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text('Demande en attente',
                        key: const Key('numero-en-attente'),
                        style: theme.textTheme.titleMedium
                            ?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
                    const SizedBox(height: 2),
                    Text('Nouveau numéro : ${telephoneMasque(d.nouveauTelephoneMasque)}',
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onPrimaryContainer)),
                  ]),
                ),
              ]),
            ),
            const SizedBox(height: 22),
            const TitreSection('La suite'),
            const CartePremium(
              child: Column(children: [
                _Etape(1, 'Votre gestionnaire vous appelle', 'Il vérifie que la demande vient bien de vous.'),
                SizedBox(height: 14),
                _Etape(2, 'Vous le rappelez avec le nouveau numéro', 'Vous lui dictez ce numéro au téléphone.'),
                SizedBox(height: 14),
                _Etape(3, 'Vous vous reconnectez', 'Une fois le numéro changé, entrez avec le nouveau.'),
              ]),
            ),
            const SizedBox(height: 14),
            Text(
              'Sans réponse, la demande expire le ${dateHeure(d.expireLe)}. D\'ici là, votre numéro actuel continue de '
              'fonctionner.',
              style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
            ),
            const SizedBox(height: 24),
            if (d.annulable)
              OutlinedButton.icon(
                key: const Key('bouton-annuler-numero'),
                onPressed: _envoi ? null : _annuler,
                style: OutlinedButton.styleFrom(
                  minimumSize: const Size.fromHeight(52),
                  foregroundColor: scheme.error,
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonChampPremium)),
                ),
                icon: const Icon(Icons.close_rounded),
                label: const Text('Annuler ma demande'),
              ),
          ],
        ),
      ),
    );
  }
}

class _Etape extends StatelessWidget {
  const _Etape(this.numero, this.titre, this.detail);

  final int numero;
  final String titre;
  final String detail;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
      CircleAvatar(
        radius: 14,
        backgroundColor: scheme.primaryContainer,
        child: Text('$numero',
            style: TextStyle(fontSize: 13, fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
      ),
      const SizedBox(width: 12),
      Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(titre, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
          const SizedBox(height: 2),
          Text(detail, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.35)),
        ]),
      ),
    ]);
  }
}

class _Encadre extends StatelessWidget {
  const _Encadre({super.key, required this.icone, required this.texte, required this.fond, required this.encre});

  final IconData icone;
  final String texte;
  final Color fond;
  final Color encre;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(14)),
        child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Icon(icone, color: encre, size: 20),
          const SizedBox(width: 10),
          Expanded(child: Text(texte, style: TextStyle(color: encre, height: 1.35))),
        ]),
      );
}
