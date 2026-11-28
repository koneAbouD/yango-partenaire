import 'inscription.dart';

class LigneCommission {
  const LigneCommission({required this.type, required this.montant, this.detail});

  final String type;
  final int montant;
  final String? detail;

  String get libelle => switch (type) {
        'ACTIVATION' => 'Prime d\'activation',
        'RETENTION' => 'Prime de rétention',
        'RECURRENTE' => 'Commission récurrente',
        'BONUS_PALIER' => 'Bonus de palier',
        'REPRISE' => 'Reprise',
        _ => type,
      };
}

class Releve {
  const Releve({
    required this.id,
    required this.prospecteurId,
    required this.mois,
    required this.total,
    required this.statut,
    this.lignes = const [],
  });

  final String id;
  final String prospecteurId;
  final String mois;
  final int total;
  final String statut;
  final List<LigneCommission> lignes;
}

class Progression {
  const Progression({
    required this.inscription,
    required this.coursesActivation,
    required this.seuilActivation,
    required this.coursesRetention,
    required this.seuilRetention,
    required this.active,
    required this.retenu,
  });

  final Inscription inscription;
  final int coursesActivation;
  final int seuilActivation;
  final int coursesRetention;
  final int seuilRetention;
  final bool active;
  final bool retenu;
}

/// Tableau de bord du prospecteur (section 10).
class Gains {
  const Gains({
    required this.inscrits,
    required this.enValidation,
    required this.crees,
    required this.actives,
    required this.retenus,
    required this.activationsDuMois,
    required this.majorationPalier,
    required this.estimationDuMois,
    this.prochainPalierA,
    this.releves = const [],
    this.pipeline = const [],
  });

  final int inscrits;
  final int enValidation;
  final int crees;
  final int actives;
  final int retenus;
  final int activationsDuMois;
  final double majorationPalier;
  final int estimationDuMois;
  final int? prochainPalierA;
  final List<Releve> releves;
  final List<Progression> pipeline;
}

class Prospecteur {
  const Prospecteur({
    required this.id,
    required this.nom,
    required this.telephone,
    required this.statut,
    required this.type,
    this.creationDirecte = false,
  });

  final String id;
  final String nom;
  final String telephone;
  final String statut;
  final String type;

  /// Chauffeurs validés d'office, véhicules ajoutés sans demande (ADR 0025).
  final bool creationDirecte;
}
