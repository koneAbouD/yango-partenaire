import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../providers/auth_controller.dart';
import '../providers/etat_auth.dart';
import 'attente_validation_page.dart';

/// Code oublié (ADR 0041) : même écran d'attente que la validation d'un téléphone. Acceptée, la demande mène au choix du
/// nouveau code ; refusée ou expirée, elle se renvoie d'ici, sans ressaisir le numéro.
class DemandeCodePage extends ConsumerStatefulWidget {
  const DemandeCodePage({super.key});

  @override
  ConsumerState<DemandeCodePage> createState() => _DemandeCodePageState();
}

class _DemandeCodePageState extends ConsumerState<DemandeCodePage> {
  bool _envoi = false;

  Future<void> _renvoyer() async {
    setState(() => _envoi = true);
    final messager = ScaffoldMessenger.of(context);
    final erreur = await ref.read(authControllerProvider.notifier).renvoyerDemandeCode();
    if (!mounted) return;
    setState(() => _envoi = false);
    if (erreur != null) messager.showSnackBar(SnackBar(content: Text(erreur)));
  }

  @override
  Widget build(BuildContext context) {
    final etat = ref.watch(authControllerProvider);
    // Acceptée ou abandonnée : le routeur quitte cette page.
    if (etat is! NouveauCodeDemande) return const Scaffold();
    return AttenteValidationPage(
      key: ValueKey(etat.demande?.demandeId),
      demande: etat.demande,
      nouveauCode: true,
      codeBloque: etat.bloque,
      echecEnvoi: etat.message,
      envoiEnCours: _envoi,
      onRenvoyer: _renvoyer,
      onQuitter: () => ref.read(authControllerProvider.notifier).abandonnerDemandeCode(),
    );
  }
}
