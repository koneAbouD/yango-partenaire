import '../../domain/entities/fidelite.dart';
import '../../domain/entities/niveau.dart';
import '../../domain/entities/promotion.dart';

int _entier(Object? v) => (v as num?)?.toInt() ?? 0;

Fidelite fideliteDepuis(Map<String, dynamic> j) => Fidelite(
      niveau: j['niveau'] as String,
      niveauSuivant: j['niveauSuivant'] as String?,
      seuilNiveauSuivant: (j['seuilNiveauSuivant'] as num?)?.toInt(),
      coursesDuMois: _entier(j['coursesDuMois']),
      points: _entier(j['points']),
      pointsParEchange: _entier(j['pointsParEchange']),
      valeurEchange: _entier(j['valeurEchange']),
      promotions: ((j['promotions'] ?? const []) as List)
          .map((p) => p as Map<String, dynamic>)
          .map((p) => PromotionEnCours(
                code: p['code'] as String,
                libelle: p['libelle'] as String,
                recurrence: p['recurrence'] as String,
                metrique: p['metrique'] as String,
                progression: _entier(p['progression']),
                objectif: _entier(p['objectif']),
                recompense: _entier(p['recompense']),
                typeGain: p['typeGain'] as String,
              ))
          .toList(),
      recompenses: recompensesDepuis(j['recompenses'] ?? const []),
      codeParrainage: (j['codeParrainage'] ?? '') as String,
      filleuls: _entier(j['filleuls']),
    );

Recompense recompenseDepuis(Map<String, dynamic> j) => Recompense(
      id: j['id'] as String,
      chauffeurId: j['chauffeurId'] as String,
      type: j['type'] as String,
      periode: j['periode'] as String,
      montant: _entier(j['montant']),
      points: _entier(j['points']),
      statut: StatutRecompense.depuis(j['statut'] as String),
      libelle: (j['libelle'] ?? '') as String,
      creeLe: DateTime.parse(j['creeLe'] as String).toLocal(),
      motif: j['motif'] as String?,
    );

List<Recompense> recompensesDepuis(dynamic data) =>
    (data as List).map((e) => recompenseDepuis(e as Map<String, dynamic>)).toList();

Promotion promotionDepuis(Map<String, dynamic> j) => Promotion(
      id: j['id'] as String,
      code: j['code'] as String,
      libelle: j['libelle'] as String,
      actif: j['actif'] as bool,
      budgetMax: (j['budgetMax'] as num?)?.toInt(),
      budgetConsomme: _entier(j['budgetConsomme']),
      definition: (j['definition'] ?? const <String, dynamic>{}) as Map<String, dynamic>,
    );

Niveau niveauDepuis(Map<String, dynamic> j) => Niveau(
      code: j['code'] as String,
      ordre: _entier(j['ordre']),
      libelle: j['libelle'] as String,
      seuilCourses: _entier(j['seuilCourses']),
      plafondCredit: _entier(j['plafondCredit']),
      delaiHeures: _entier(j['delaiHeures']),
      nombreVersements: _entier(j['nombreVersements']),
      validationAuto: j['validationAuto'] as bool,
      multiplicateurPoints: (j['multiplicateurPoints'] as num).toDouble(),
      workRuleId: j['workRuleId'] as String?,
    );
