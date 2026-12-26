import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../providers/auth_controller.dart';
import '../providers/etat_auth.dart';
import '../widgets/marque_code.dart';

/// Reconnexion alors qu'un code existe déjà sur l'appareil : il est redemandé plutôt que d'en choisir un autre.
class RepriseCodePage extends ConsumerStatefulWidget {
  const RepriseCodePage({super.key});

  @override
  ConsumerState<RepriseCodePage> createState() => _RepriseCodePageState();
}

class _RepriseCodePageState extends ConsumerState<RepriseCodePage> {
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
    final issue = await ref.read(authControllerProvider.notifier).reprendreCode(_saisie);
    if (!mounted) return;
    switch (issue) {
      case CodeFaux(:final essaisRestants):
        _refuser('Code incorrect. $essaisRestants essai(s) restant(s).');
      case Patienter(:final duree):
        _refuser('Trop de tentatives. Réessayez dans ${duree.inSeconds + 1} s.');
      case Deverrouille():
      case ReconnexionRequise():
      case HorsLigne():
      case BiometrieEchouee():
        setState(() {
          _occupe = false;
          _saisie = '';
        });
    }
  }

  void _refuser(String message) => setState(() {
        _occupe = false;
        _saisie = '';
        _message = message;
        _erreurs++;
      });

  Future<void> _codeOublie() async {
    if (!await confirmerCodeOublie(context) || !mounted) return;
    setState(() {
      _occupe = true;
      _message = null;
    });
    final erreur = await ref.read(authControllerProvider.notifier).oublierCode();
    if (!mounted) return;
    setState(() {
      _occupe = false;
      _saisie = '';
      _message = erreur;
    });
  }

  @override
  Widget build(BuildContext context) {
    final nom = switch (ref.watch(authControllerProvider)) { RepriseCode(:final nom) => nom, _ => null };
    return Scaffold(
      body: PinLayout(
        theme: themeCode(context),
        brand: const MarqueCode(),
        title: nom == null ? 'Votre code d\'accès' : 'Bon retour $nom',
        prompt: 'Saisissez le code d\'accès de cet appareil',
        length: PinService.codeLength,
        filled: _saisie.length,
        errorTick: _erreurs,
        message: _message,
        busy: _occupe,
        onDigit: _chiffre,
        onBackspace: () {
          if (!_occupe && _saisie.isNotEmpty) setState(() => _saisie = _saisie.substring(0, _saisie.length - 1));
        },
        action: IconButton(
          tooltip: 'Se déconnecter',
          icon: const Icon(Icons.logout),
          onPressed: _occupe
              ? null
              : () async {
                  if (await confirmerDeconnexion(context)) {
                    await ref.read(authControllerProvider.notifier).deconnecter();
                  }
                },
        ),
        footer: TextButton(
          key: const Key('code-oublie-reprise'),
          onPressed: _occupe ? null : _codeOublie,
          child: const Text('Code oublié ?'),
        ),
      ),
    );
  }
}
