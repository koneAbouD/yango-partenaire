/// Règle de promotion configurable (section 5.3). La définition suit le schéma JSON du backend.
class Promotion {
  const Promotion({
    required this.id,
    required this.code,
    required this.libelle,
    required this.actif,
    required this.budgetMax,
    required this.budgetConsomme,
    required this.definition,
  });

  final String id;
  final String code;
  final String libelle;
  final bool actif;
  final int? budgetMax;
  final int budgetConsomme;
  final Map<String, dynamic> definition;

  String get recurrence => (definition['periode'] as Map?)?['recurrence'] as String? ?? '';

  /// Résumé lisible de la première condition et de la récompense.
  String get resume {
    final conditions = (definition['conditions'] as List?) ?? const [];
    final recompense = (definition['recompense'] as Map?) ?? const {};
    final premiere = conditions.isEmpty ? null : conditions.first as Map;
    final condition =
        premiere == null ? '' : '${libelleMetrique(premiere['metrique'] as String)} ${premiere['operateur']} ${premiere['valeur']}';
    final gain = switch (recompense['type']) {
      'MONTANT' => '${recompense['valeur']} FCFA',
      'POURCENTAGE' => '${recompense['valeur']} %',
      'POINTS' => '${recompense['valeur']} points',
      _ => '',
    };
    return '$condition → $gain';
  }
}

/// Nouvelle règle saisie au back-office, traduite dans le format du schéma `regle-promotion`.
class NouvellePromotion {
  const NouvellePromotion({
    required this.code,
    required this.libelle,
    required this.recurrence,
    required this.debut,
    this.fin,
    this.niveaux = const [],
    required this.metrique,
    required this.seuil,
    required this.typeGain,
    required this.valeur,
    this.budgetMax,
    this.cumulable = true,
    this.priorite = 0,
  });

  final String code;
  final String libelle;
  final String recurrence;
  final DateTime debut;
  final DateTime? fin;
  final List<String> niveaux;
  final String metrique;
  final num seuil;
  final String typeGain;
  final num valeur;
  final int? budgetMax;
  final bool cumulable;
  final int priorite;

  Map<String, Object?> definition() {
    String jour(DateTime d) => d.toIso8601String().substring(0, 10);
    return {
      'type': typeGain == 'POINTS' ? 'POINTS' : 'BONUS_OBJECTIF',
      'cible': {'tous': niveaux.isEmpty, if (niveaux.isNotEmpty) 'niveaux': niveaux},
      'periode': {'debut': jour(debut), if (fin != null) 'fin': jour(fin!), 'recurrence': recurrence},
      'conditions': [
        {'metrique': metrique, 'operateur': '>=', 'valeur': seuil},
      ],
      'recompense': {
        'type': typeGain,
        'valeur': valeur,
        if (typeGain == 'POURCENTAGE') 'base': 'MONTANT_REMBOURSE',
      },
      'budgetMax': ?budgetMax,
      'cumulable': cumulable,
      'priorite': priorite,
    };
  }
}

String libelleMetrique(String code) => switch (code) {
      'COURSES_TERMINEES' => 'Courses',
      'HEURES_CONNEXION' => 'Heures en ligne',
      'MONTANT_REMBOURSE' => 'Remboursé (FCFA)',
      'RETARDS' => 'Retards',
      'ANCIENNETE_JOURS' => 'Ancienneté (jours)',
      'FILLEULS_ACTIFS' => 'Filleuls actifs',
      'TAUX_ANNULATION' => 'Annulations (%)',
      _ => code,
    };

String libelleRecurrence(String code) => switch (code) {
      'QUOTIDIENNE' => 'Chaque jour',
      'HEBDOMADAIRE' => 'Chaque semaine',
      'MENSUELLE' => 'Chaque mois',
      'PONCTUELLE' => 'Ponctuelle',
      _ => code,
    };
