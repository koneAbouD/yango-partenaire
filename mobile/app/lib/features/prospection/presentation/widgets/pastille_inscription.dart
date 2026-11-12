import 'package:flutter/material.dart';

import '../../domain/entities/statut_inscription.dart';

class PastilleInscription extends StatelessWidget {
  const PastilleInscription(this.statut, {super.key});

  final StatutInscription statut;

  @override
  Widget build(BuildContext context) {
    final couleur = switch (statut) {
      StatutInscription.creee => Colors.green,
      StatutInscription.rejetee || StatutInscription.rejeteeDoublon || StatutInscription.fraude => Colors.red,
      StatutInscription.echecCreation => Colors.deepOrange,
      _ => Colors.orange,
    };
    return Chip(
      label: Text(statut.libelle, style: TextStyle(color: couleur.shade900, fontSize: 12)),
      backgroundColor: couleur.shade50,
      side: BorderSide(color: couleur.shade200),
      visualDensity: VisualDensity.compact,
    );
  }
}
