import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../../core/network/api_client.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../domain/repositories/remboursement_repository.dart';
import '../../../../core/error/failure.dart';

/// Dialogue d'encaissement en espèces ; la clé d'idempotence est fixée à l'ouverture du dialogue.
/// Renvoie `true` si l'encaissement a été enregistré.
Future<bool> encaisserEspeces(BuildContext context, RemboursementRepository repository, String chauffeurId,
    int suggestion) async {
  final montant = TextEditingController(text: '$suggestion');
  final reference = TextEditingController();
  final cle = ApiClient.nouvelleCle();
  final confirme = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      title: const Text('Encaisser en espèces'),
      content: Column(mainAxisSize: MainAxisSize.min, children: [
        TextField(
          controller: montant,
          keyboardType: TextInputType.number,
          inputFormatters: [FilteringTextInputFormatter.digitsOnly],
          decoration: const InputDecoration(labelText: 'Montant', suffixText: 'FCFA'),
        ),
        TextField(controller: reference, decoration: const InputDecoration(labelText: 'N° de reçu (facultatif)')),
      ]),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
        FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Encaisser')),
      ],
    ),
  );
  final valeur = int.tryParse(montant.text);
  if (confirme != true || valeur == null || valeur <= 0 || !context.mounted) return false;
  return executer(
    context,
    () => repository
        .encaisserEspeces(chauffeurId, valeur,
            reference: reference.text.trim().isEmpty ? null : reference.text.trim(), cle: cle)
        .ouEchec(),
    succes: '${fcfa(valeur)} encaissés',
  );
}
