import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/widgets/tuile_raccourci.dart';
import '../providers/vehicule_providers.dart';

/// Véhicule du chauffeur dans la grille de raccourcis de l'accueil : la plaque en titre, la marque et le modèle en
/// sous-titre, et la mention « Changer de véhicule ». Un appui ouvre le changement de véhicule. La tuile garde sa
/// place pendant le chargement et en cas d'erreur : la grille ne se décale pas.
class CarteVehicule extends ConsumerWidget {
  const CarteVehicule({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final vehicule = ref.watch(monVehiculeProvider);
    final (titre, sousTitre) = switch (vehicule) {
      AsyncData(value: null) => ('Aucun véhicule', null),
      AsyncData(:final value?) => (
          value.immatriculation ?? value.libelle ?? 'Mon véhicule',
          value.immatriculation == null ? null : value.libelle,
        ),
      AsyncError() => ('Mon véhicule', null),
      _ => ('Mon véhicule', '…'),
    };
    final aucun = vehicule is AsyncData && vehicule.value == null;
    return TuileRaccourci(
      key: const Key('carte-vehicule'),
      cleBouton: const Key('bouton-ouvrir-changement-vehicule'),
      icone: Icons.directions_car_outlined,
      titre: titre,
      sousTitre: sousTitre,
      action: aucun ? 'Ajouter un véhicule' : 'Changer de véhicule',
      onTap: () => context.push('/chauffeur/vehicule'),
    );
  }
}
