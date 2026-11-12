import 'package:flutter/material.dart';

import '../../domain/entities/fidelite.dart';

class PastilleRecompense extends StatelessWidget {
  const PastilleRecompense(this.statut, {super.key});

  final StatutRecompense statut;

  @override
  Widget build(BuildContext context) {
    final couleur = switch (statut) {
      StatutRecompense.versee => Colors.green,
      StatutRecompense.enAttente => Colors.orange,
      StatutRecompense.refusee || StatutRecompense.echec => Colors.red,
      _ => Colors.blueGrey,
    };
    return Chip(
      label: Text(statut.libelle),
      labelStyle: TextStyle(color: couleur.shade800, fontSize: 12),
      backgroundColor: couleur.shade50,
      side: BorderSide.none,
      visualDensity: VisualDensity.compact,
    );
  }
}
