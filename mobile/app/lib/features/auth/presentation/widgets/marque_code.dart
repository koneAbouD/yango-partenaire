import 'package:flutter/material.dart';

/// Marque affichée en tête des écrans de code d'accès.
class MarqueCode extends StatelessWidget {
  const MarqueCode({super.key});

  @override
  Widget build(BuildContext context) => Column(mainAxisSize: MainAxisSize.min, children: [
        Icon(Icons.local_taxi, size: 56, color: Theme.of(context).colorScheme.primary),
        Text('Partenaire Yango', style: Theme.of(context).textTheme.titleMedium),
      ]);
}

/// Confirmation commune aux écrans de code : la déconnexion garde le code, redemandé à la prochaine connexion.
Future<bool> confirmerDeconnexion(BuildContext context) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Se déconnecter ?'),
        content: const Text('Vous gardez votre code d\'accès : il vous sera redemandé à la prochaine connexion.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Se déconnecter')),
        ],
      ),
    ) ??
    false;
