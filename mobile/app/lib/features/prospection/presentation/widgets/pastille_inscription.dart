import 'package:flutter/material.dart';

import '../../domain/entities/etape_inscription.dart';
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
    return _Pastille(statut.libelle, couleur);
  }
}

/// Même code couleur que les dossiers de chauffeurs : vert créé, rouge refusé, orange à valider.
class PastilleDemandeVehicule extends StatelessWidget {
  const PastilleDemandeVehicule(this.statut, {super.key});

  final StatutDemandeVehicule statut;

  @override
  Widget build(BuildContext context) => _Pastille(
      statut.libelle,
      switch (statut) {
        StatutDemandeVehicule.acceptee => Colors.green,
        StatutDemandeVehicule.refusee => Colors.red,
        StatutDemandeVehicule.enAttente => Colors.orange,
      });
}

/// Pastille arrondie : texte foncé sur fond pâle de la même teinte.
class _Pastille extends StatelessWidget {
  const _Pastille(this.texte, this.couleur);

  final String texte;
  final MaterialColor couleur;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: couleur.shade50,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: couleur.shade200),
      ),
      child: Text(
        texte,
        style: TextStyle(color: couleur.shade900, fontSize: 12, fontWeight: FontWeight.w600),
      ),
    );
  }
}
