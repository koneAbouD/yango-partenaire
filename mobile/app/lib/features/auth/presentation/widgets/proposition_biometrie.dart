import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../providers/auth_controller.dart';

/// Propose une fois le déverrouillage biométrique, à l'entrée dans l'application (repris d'Immobilier Manager).
///
/// L'invite ne peut pas vivre sur l'écran du code : il disparaît à l'instant où le code est accepté. Elle
/// s'accroche donc à l'accueil qui lui succède — que l'utilisateur vienne de choisir son code, de le reprendre
/// après une reconnexion ou de déverrouiller l'application.
///
/// Une seule proposition dans la vie de l'installation, refus compris : l'option reste ensuite dans Réglages.
class PropositionBiometrie extends ConsumerStatefulWidget {
  const PropositionBiometrie({super.key, required this.child});

  final Widget child;

  @override
  ConsumerState<PropositionBiometrie> createState() => _PropositionBiometrieState();
}

class _PropositionBiometrieState extends ConsumerState<PropositionBiometrie> {
  @override
  void initState() {
    super.initState();
    // Après le premier rendu : l'accueil est à l'écran, la boîte se pose dessus au lieu de le retarder.
    WidgetsBinding.instance.addPostFrameCallback((_) => _proposer());
  }

  Future<void> _proposer() async {
    final auth = ref.read(authControllerProvider.notifier);
    final dispo = await auth.biometrieAProposer();
    if (!mounted || dispo == null) return;
    // Notée avant la réponse : un refus, ou une interruption, ne doit pas revenir au prochain démarrage.
    await auth.biometrieProposee();
    if (!mounted) return;
    final accepte = await showDialog<bool>(
      context: context,
      builder: (_) => _Proposition(dispo: dispo),
    );
    if (!mounted || accepte != true) return;
    final erreur = await auth.activerBiometrie();
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(erreur ?? '${_majuscule(dispo.libelle)} activé pour déverrouiller l\'application.'),
        backgroundColor: erreur == null ? null : Theme.of(context).colorScheme.error,
      ),
    );
  }

  @override
  Widget build(BuildContext context) => widget.child;
}

String _majuscule(String texte) => texte.isEmpty ? texte : texte[0].toUpperCase() + texte.substring(1);

class _Proposition extends StatelessWidget {
  const _Proposition({required this.dispo});

  final BiometricAvailability dispo;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return AlertDialog(
      key: const Key('proposition-biometrie'),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      insetPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 24),
      scrollable: true,
      actionsPadding: const EdgeInsets.fromLTRB(24, 0, 24, 24),
      title: Column(
        children: [
          Container(
            width: 56,
            height: 56,
            decoration: BoxDecoration(color: scheme.primaryContainer, shape: BoxShape.circle),
            child: Icon(dispo.icone, size: 30, color: scheme.onPrimaryContainer),
          ),
          const SizedBox(height: 14),
          Text('Utiliser ${dispo.libelleAvecArticle} ?', textAlign: TextAlign.center),
        ],
      ),
      content: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 360),
        child: Text(
          'Vous ouvrirez l\'application d\'un geste, sans saisir vos ${PinService.codeLength} chiffres. Votre code '
          'reste actif et vous sera redemandé si la reconnaissance échoue.',
          textAlign: TextAlign.center,
          style: TextStyle(fontSize: 13, height: 1.4, color: scheme.onSurfaceVariant),
        ),
      ),
      actions: [
        Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            FilledButton(
              key: const Key('activer-biometrie'),
              onPressed: () => Navigator.of(context).pop(true),
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
              child: const Text('Activer'),
            ),
            const SizedBox(height: 10),
            OutlinedButton(
              onPressed: () => Navigator.of(context).pop(false),
              style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(52)),
              child: const Text('Plus tard'),
            ),
          ],
        ),
      ],
    );
  }
}
