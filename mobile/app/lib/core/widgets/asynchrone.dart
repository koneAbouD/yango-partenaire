import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../error/failure.dart';

/// Affiche chargement, erreur (avec « Réessayer ») ou données d'un [AsyncValue].
class Asynchrone<T> extends StatelessWidget {
  const Asynchrone({super.key, required this.valeur, required this.donnees, this.reessayer});

  final AsyncValue<T> valeur;
  final Widget Function(T) donnees;
  final VoidCallback? reessayer;

  @override
  Widget build(BuildContext context) => valeur.when(
        data: donnees,
        loading: () => const Center(child: Padding(padding: EdgeInsets.all(32), child: CircularProgressIndicator())),
        error: (e, _) => MessageErreur(erreur: e, reessayer: reessayer),
      );
}

class MessageErreur extends StatelessWidget {
  const MessageErreur({super.key, required this.erreur, this.reessayer});

  final Object erreur;
  final VoidCallback? reessayer;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Icon(Icons.error_outline, color: Theme.of(context).colorScheme.error, size: 40),
            const SizedBox(height: 12),
            Text(messageDe(erreur), textAlign: TextAlign.center),
            if (reessayer != null) ...[
              const SizedBox(height: 12),
              OutlinedButton.icon(onPressed: reessayer, icon: const Icon(Icons.refresh), label: const Text('Réessayer')),
            ],
          ]),
        ),
      );
}
