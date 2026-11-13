import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../providers/auth_controller.dart';
import '../widgets/marque_code.dart';

enum _Etape { actuel, nouveau, confirmation }

/// Choix du code d'accès, comme VTC Manager. Après la connexion ([changement] faux) : obligatoire, la seule autre
/// issue est la déconnexion ; une fois installé, la biométrie est proposée. Depuis les réglages ([changement]
/// vrai) : le code actuel est d'abord demandé.
class ChoixCodePage extends ConsumerStatefulWidget {
  const ChoixCodePage({super.key, this.nom, this.changement = false});

  final String? nom;
  final bool changement;

  @override
  ConsumerState<ChoixCodePage> createState() => _ChoixCodePageState();
}

class _ChoixCodePageState extends ConsumerState<ChoixCodePage> {
  late _Etape _etape = widget.changement ? _Etape.actuel : _Etape.nouveau;
  String _saisie = '';
  String? _actuel;
  String? _nouveau;
  String? _message;
  int _erreurs = 0;
  bool _occupe = false;

  Future<void> _chiffre(String chiffre) async {
    if (_occupe || _saisie.length >= PinService.codeLength) return;
    setState(() {
      _saisie += chiffre;
      _message = null;
    });
    if (_saisie.length == PinService.codeLength) await _valider();
  }

  void _effacer() {
    if (_occupe || _saisie.isEmpty) return;
    setState(() => _saisie = _saisie.substring(0, _saisie.length - 1));
  }

  Future<void> _valider() async {
    switch (_etape) {
      case _Etape.actuel:
        setState(() {
          _actuel = _saisie;
          _saisie = '';
          _etape = _Etape.nouveau;
        });
      case _Etape.nouveau:
        final invalide = PinService.validate(_saisie);
        if (invalide != null) return _refuser(invalide);
        setState(() {
          _nouveau = _saisie;
          _saisie = '';
          _etape = _Etape.confirmation;
        });
      case _Etape.confirmation:
        if (_saisie != _nouveau) {
          setState(() => _etape = _Etape.nouveau);
          return _refuser('Les deux codes ne correspondent pas. Recommencez.');
        }
        await _installer();
    }
  }

  Future<void> _installer() async {
    setState(() => _occupe = true);
    final auth = ref.read(authControllerProvider.notifier);
    final erreur = widget.changement
        ? await auth.changerCode(actuel: _actuel!, nouveau: _saisie)
        : await auth.configurerCode(_saisie, entrer: false);
    if (!mounted) return;
    if (erreur != null) {
      setState(() {
        _etape = widget.changement ? _Etape.actuel : _Etape.nouveau;
        _actuel = null;
      });
      return _refuser(erreur);
    }
    if (widget.changement) {
      Navigator.of(context).pop(true);
      return;
    }
    await _proposerBiometrie();
    await auth.entrer();
  }

  /// Proposée une seule fois, sur un appareil compatible.
  Future<void> _proposerBiometrie() async {
    final auth = ref.read(authControllerProvider.notifier);
    final dispo = await auth.biometrieAProposer();
    if (dispo == null || !mounted) return;
    await auth.biometrieProposee();
    if (!mounted) return;
    final accepte = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: Icon(dispo.icone),
        title: Text('Utiliser ${dispo.libelleAvecArticle} ?'),
        content: const Text('Vous pourrez rouvrir l\'application sans saisir votre code. Le code reste valable.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Plus tard')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Activer')),
        ],
      ),
    );
    if (accepte == true) {
      final erreur = await auth.activerBiometrie();
      if (erreur != null && mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(erreur)));
    }
  }

  void _refuser(String message) => setState(() {
        _occupe = false;
        _saisie = '';
        _message = message;
        _erreurs++;
      });

  String get _titre => switch (_etape) {
        _Etape.actuel => 'Code actuel',
        _Etape.nouveau => widget.changement ? 'Nouveau code' : (widget.nom == null ? 'Bienvenue' : 'Bienvenue ${widget.nom}'),
        _Etape.confirmation => 'Confirmez votre code',
      };

  String get _consigne => switch (_etape) {
        _Etape.actuel => 'Saisissez votre code actuel',
        _Etape.nouveau => 'Choisissez un code d\'accès à ${PinService.codeLength} chiffres\n'
            'pour rouvrir l\'application plus vite',
        _Etape.confirmation => 'Saisissez à nouveau les ${PinService.codeLength} chiffres',
      };

  @override
  Widget build(BuildContext context) => Scaffold(
        body: PinLayout(
          theme: PinTheme.of(context),
          brand: const MarqueCode(),
          title: _titre,
          prompt: _consigne,
          length: PinService.codeLength,
          filled: _saisie.length,
          errorTick: _erreurs,
          message: _message,
          busy: _occupe,
          onDigit: _chiffre,
          onBackspace: _effacer,
          action: IconButton(
            tooltip: widget.changement ? 'Annuler' : 'Se déconnecter',
            icon: Icon(widget.changement ? Icons.close : Icons.logout),
            onPressed: _occupe
                ? null
                : widget.changement
                    ? () => Navigator.of(context).pop(false)
                    : () async {
                        if (await confirmerDeconnexion(context)) {
                          await ref.read(authControllerProvider.notifier).deconnecter();
                        }
                      },
          ),
        ),
      );
}
