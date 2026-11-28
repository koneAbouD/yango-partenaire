import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/fidelite/domain/entities/fidelite.dart';
import 'package:partenaire/features/fidelite/domain/entities/promotion.dart';

void main() {
  test('une nouvelle promotion est traduite au format du schéma regle-promotion', () {
    final p = NouvellePromotion(
      code: 'WEEKEND',
      libelle: 'Week-end',
      recurrence: 'HEBDOMADAIRE',
      debut: DateTime(2026, 11, 2),
      niveaux: const ['OR'],
      metrique: 'COURSES_TERMINEES',
      seuil: 60,
      typeGain: 'POURCENTAGE',
      valeur: 2,
      budgetMax: 50000,
      cumulable: false,
    );

    expect(p.definition(), {
      'type': 'BONUS_OBJECTIF',
      'cible': {'tous': false, 'niveaux': ['OR']},
      'periode': {'debut': '2026-11-02', 'recurrence': 'HEBDOMADAIRE'},
      'conditions': [
        {'metrique': 'COURSES_TERMINEES', 'operateur': '>=', 'valeur': 60},
      ],
      'recompense': {'type': 'POURCENTAGE', 'valeur': 2, 'base': 'MONTANT_REMBOURSE'},
      'budgetMax': 50000,
      'cumulable': false,
      'priorite': 0,
    });
  });

  test('sans niveau coché, la promotion cible tous les chauffeurs', () {
    final definition = NouvellePromotion(
            code: 'TOUS', libelle: 'Tous', recurrence: 'MENSUELLE', debut: DateTime(2026, 11, 1),
            metrique: 'HEURES_CONNEXION', seuil: 100, typeGain: 'POINTS', valeur: 200)
        .definition();
    expect(definition['cible'], {'tous': true});
    expect(definition['type'], 'POINTS');
    expect(definition.containsKey('budgetMax'), isFalse);
  });

  test('lots de points disponibles et progression vers le niveau suivant', () {
    const f = Fidelite(
        niveau: 'ARGENT', niveauSuivant: 'OR', seuilNiveauSuivant: 150, coursesDuMois: 75, points: 1200,
        pointsParEchange: 500, valeurEchange: 2500, promotions: [], recompenses: [], codeParrainage: 'ABCD1234',
        filleuls: 0);
    expect(f.lotsDisponibles, 2);
    expect(f.progressionNiveau, 0.5);
  });
}
