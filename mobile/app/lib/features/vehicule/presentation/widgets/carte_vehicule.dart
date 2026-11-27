import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/widgets/tuile_raccourci.dart';
import '../providers/vehicule_providers.dart';

/// Véhicule du chauffeur dans la grille de raccourcis de l'accueil : la plaque en titre, la marque et le modèle en
/// sous-titre. Un appui ouvre le changement de véhicule. La tuile garde sa place pendant le chargement et en cas
/// d'erreur : la grille ne se décale pas, le véhicule n'est qu'une information.
class CarteVehicule extends ConsumerWidget {
  const CarteVehicule({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final (titre, sousTitre) = switch (ref.watch(monVehiculeProvider)) {
      AsyncData(value: null) => ('Aucun véhicule', 'Ajouter un véhicule'),
      AsyncData(:final value?) => (
          value.immatriculation ?? value.libelle ?? 'Mon véhicule',
          value.immatriculation == null ? 'Changer' : (value.libelle ?? 'Changer'),
        ),
      AsyncError() => ('Mon véhicule', 'Changer'),
      _ => ('Mon véhicule', '…'),
    };
    return TuileRaccourci(
      key: const Key('carte-vehicule'),
      cleBouton: const Key('bouton-ouvrir-changement-vehicule'),
      icone: Icons.directions_car_outlined,
      titre: titre,
      sousTitre: sousTitre,
      onTap: () => context.push('/chauffeur/vehicule'),
    );
  }
}
