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
    // Pastille arrondie : vert créé, rouge refusé, orange en cours. Texte foncé sur fond pâle de la même teinte.
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: couleur.shade50,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: couleur.shade200),
      ),
      child: Text(
        statut.libelle,
        style: TextStyle(color: couleur.shade900, fontSize: 12, fontWeight: FontWeight.w600),
      ),
    );
  }
}
