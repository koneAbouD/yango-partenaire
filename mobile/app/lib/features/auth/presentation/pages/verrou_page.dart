import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../providers/auth_controller.dart';
import '../providers/etat_auth.dart';
import '../widgets/marque_code.dart';

/// Écran d'accès : la session est ouverte, le code d'accès (ou la biométrie) suffit à la rouvrir.
class VerrouPage extends ConsumerStatefulWidget {
  const VerrouPage({super.key});

  @override
  ConsumerState<VerrouPage> createState() => _VerrouPageState();
}

class _VerrouPageState extends ConsumerState<VerrouPage> {
  String _saisie = '';
  String? _message;
  int _erreurs = 0;
  bool _occupe = false;
  BiometricAvailability? _biometrie;
  bool _inviteSysteme = false;

  @override
  void initState() {
    super.initState();
    final etat = ref.read(authControllerProvider);
    if (etat is Verrouille) _message = etat.message;
    _preparerBiometrie();
  }

  /// Si l'option est active, l'invite système est lancée d'emblée : c'est le geste attendu.
  Future<void> _preparerBiometrie() async {
    final auth = ref.read(authControllerProvider.notifier);
    if (!await auth.biometrieActive()) return;
    final dispo = await auth.disponibiliteBiometrie();
    if (!mounted || !dispo.disponible) return;
    setState(() => _biometrie = dispo);
    await _parBiometrie();
  }

  Future<void> _parBiometrie() async {
    if (_occupe || _inviteSysteme) return;
    setState(() {
      _inviteSysteme = true;
      _message = null;
    });
    final auth = ref.read(authControllerProvider.notifier);
    final issue = await auth.deverrouillerParBiometrie(siAccepte: () {
      if (mounted) setState(() => _occupe = true);
    });
    if (!mounted) return;
    _inviteSysteme = false;
    _traiter(issue);
    if (issue is BiometrieEchouee && !await auth.biometrieActive() && mounted) setState(() => _biometrie = null);
  }

  Future<void> _chiffre(String chiffre) async {
    if (_occupe || _saisie.length >= PinService.codeLength) return;
    setState(() {
      _saisie += chiffre;
      _message = null;
    });
    if (_saisie.length == PinService.codeLength) {
      setState(() => _occupe = true);
      final issue = await ref.read(authControllerProvider.notifier).deverrouiller(_saisie);
      if (mounted) _traiter(issue);
    }
  }

  void _effacer() {
    if (_occupe || _saisie.isEmpty) return;
    setState(() => _saisie = _saisie.substring(0, _saisie.length - 1));
  }

  void _traiter(IssueDeverrouillage issue) {
    switch (issue) {
      case Deverrouille():
      case ReconnexionRequise():
        setState(() {
          _occupe = false;
          _saisie = '';
        });
      case CodeFaux(:final essaisRestants):
        _refuser(essaisRestants == 1
            ? 'Code incorrect. Dernier essai avant déconnexion.'
            : 'Code incorrect. $essaisRestants essais restants.');
      case Patienter(:final duree):
        _refuser('Trop de tentatives. Réessayez dans ${duree.inSeconds + 1} s.');
      case BiometrieEchouee(:final message):
        message == null ? setState(() => _occupe = false) : _refuser(message);
      case HorsLigne(:final message):
        // Le code était juste : pas d'erreur comptée, seulement le message.
        setState(() {
          _occupe = false;
          _saisie = '';
          _message = message;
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
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Code oublié ?'),
        content: const Text('Votre code sera effacé de cet appareil. Reconnectez-vous, puis choisissez un nouveau code.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Effacer le code')),
        ],
      ),
    );
    if (confirme == true) await ref.read(authControllerProvider.notifier).oublierCode();
  }

  @override
  Widget build(BuildContext context) {
    final biometrie = _biometrie;
    final nom = switch (ref.watch(authControllerProvider)) { Verrouille(:final nom) => nom, _ => null };
    return Scaffold(
      body: PinLayout(
        theme: themeCode(context),
        brand: const MarqueCode(),
        topSpacing: 48,
        title: nom == null ? null : 'Bonjour $nom',
        prompt: biometrie == null
            ? 'Saisissez votre code d\'accès'
            : 'Utilisez ${biometrie.libelleAvecArticle} ou saisissez votre code',
        length: PinService.codeLength,
        filled: _saisie.length,
        errorTick: _erreurs,
        message: _message,
        busy: _occupe,
        onDigit: _chiffre,
        onBackspace: _effacer,
        auxKey: biometrie == null
            ? null
            : PinAuxKey(
                icon: biometrie.icone,
                label: 'Déverrouiller avec ${biometrie.libelleAvecArticle}',
                onTap: _parBiometrie),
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
            key: const Key('code-oublie'), onPressed: _occupe ? null : _codeOublie, child: const Text('Code oublié ?')),
      ),
    );
  }
}
