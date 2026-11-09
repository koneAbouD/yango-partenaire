import 'package:api_client/api_client.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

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

String messageDe(Object erreur) => erreur is ErreurApi ? erreur.message : 'Une erreur inattendue est survenue.';

/// Exécute une action et affiche son résultat dans une SnackBar.
Future<bool> executer(BuildContext context, Future<void> Function() action, {String? succes}) async {
  final messager = ScaffoldMessenger.of(context);
  try {
    await action();
    if (succes != null) {
      messager.showSnackBar(SnackBar(content: Text(succes)));
    }
    return true;
  } catch (e) {
    messager.showSnackBar(SnackBar(content: Text(messageDe(e)), backgroundColor: Colors.red.shade700));
    return false;
  }
}

/// Demande un texte obligatoire (motif de refus, de contentieux…).
Future<String?> demanderTexte(BuildContext context, {required String titre, required String libelle}) {
  final controleur = TextEditingController();
  return showDialog<String>(
    context: context,
    builder: (context) => AlertDialog(
      title: Text(titre),
      content: TextField(controller: controleur, autofocus: true, decoration: InputDecoration(labelText: libelle)),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
        FilledButton(
          onPressed: () {
            if (controleur.text.trim().isNotEmpty) Navigator.pop(context, controleur.text.trim());
          },
          child: const Text('Confirmer'),
        ),
      ],
    ),
  );
}

class PastilleStatut extends StatelessWidget {
  const PastilleStatut(this.statut, {super.key});

  final StatutAvance statut;

  @override
  Widget build(BuildContext context) {
    final couleur = switch (statut) {
      StatutAvance.soldee => Colors.green,
      StatutAvance.enRetard || StatutAvance.contentieux || StatutAvance.echecRecharge => Colors.red,
      StatutAvance.refusee || StatutAvance.annulee => Colors.grey,
      StatutAvance.demandee || StatutAvance.validee || StatutAvance.rechargeEnCours => Colors.orange,
      _ => Colors.blue,
    };
    return Chip(
      label: Text(statut.libelle, style: TextStyle(color: couleur.shade900, fontSize: 12)),
      backgroundColor: couleur.shade50,
      side: BorderSide(color: couleur.shade200),
      visualDensity: VisualDensity.compact,
    );
  }
}
