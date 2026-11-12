import 'package:flutter/material.dart';

import '../../domain/entities/statut_avance.dart';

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
