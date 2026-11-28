import 'package:flutter/material.dart';

import '../error/failure.dart';
import '../utils/saisies.dart';

/// Exécute une action et affiche son résultat dans une SnackBar.
Future<bool> executer(BuildContext context, Future<void> Function() action, {String? succes}) async {
  final messager = ScaffoldMessenger.of(context);
  try {
    await action();
    if (succes != null) {
      messager.showSnackBar(SnackBar(content: Text(succes)));
    }
    return true;
  } catch (e, pile) {
    // Les erreurs non métier (« erreur inattendue ») restent diagnostiquables dans la console.
    if (Failure.depuis(e) is UnknownFailure) debugPrint('Action en échec : $e\n$pile');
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
      content: TextField(
        controller: controleur,
        autofocus: true,
        maxLines: 3,
        minLines: 1,
        inputFormatters: Saisies.texteLibre,
        decoration: InputDecoration(labelText: libelle, helperText: '500 caractères au plus'),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
        FilledButton(
          onPressed: () {
            final texte = Saisies.nettoyer(controleur.text);
            if (texte.isNotEmpty) Navigator.pop(context, texte);
          },
          child: const Text('Confirmer'),
        ),
      ],
    ),
  );
}
