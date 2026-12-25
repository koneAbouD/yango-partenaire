import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/widgets/ui_premium.dart';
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
    final accepte = await confirmerPremium(
      context,
      cle: const Key('proposition-biometrie'),
      titre: 'Utiliser ${dispo.libelleAvecArticle} ?',
      icone: dispo.icone,
      sujet: 'Ouvrez l\'application d\'un geste',
      detail: 'Plus besoin de saisir vos ${PinService.codeLength} chiffres. Votre code reste actif et vous sera '
          'redemandé si la reconnaissance échoue.',
      action: 'Activer',
      renoncer: 'Plus tard',
      cleAction: const Key('activer-biometrie'),
    );
    if (!mounted || !accepte) return;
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
