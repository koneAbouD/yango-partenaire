import 'package:flutter/material.dart';

import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/gestion_parc.dart';

/// Pastille du statut Yango d'un véhicule (`park_profile.status`).
PastilleStatutPremium pastilleStatutVehicule(String? statut) => PastilleStatutPremium(
      texte: statutsVehicule[statut] ?? 'Statut inconnu',
      couleur: switch (statut) {
        'working' => Colors.green,
        'repairing' => Colors.orange,
        'no_driver' => Colors.blueGrey,
        'pending' => Colors.amber,
        _ => Colors.grey,
      },
    );
