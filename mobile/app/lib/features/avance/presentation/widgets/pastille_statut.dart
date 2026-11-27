import 'package:flutter/material.dart';

import '../../../../core/widgets/ui_premium.dart';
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
    return PastilleStatutPremium(texte: statut.libelle, couleur: couleur);
  }
}
