/// Paramètres d'un niveau de fidélité (section 5.2), modifiables par l'administrateur.
class Niveau {
  const Niveau({
    required this.code,
    required this.ordre,
    required this.libelle,
    required this.seuilCourses,
    required this.plafondCredit,
    required this.delaiHeures,
    required this.nombreVersements,
    required this.validationAuto,
    required this.multiplicateurPoints,
    this.workRuleId,
  });

  final String code;
  final int ordre;
  final String libelle;
  final int seuilCourses;
  final int plafondCredit;
  final int delaiHeures;
  final int nombreVersements;
  final bool validationAuto;
  final double multiplicateurPoints;
  final String? workRuleId;

  Niveau copie({int? seuilCourses, int? plafondCredit, int? delaiHeures, double? multiplicateurPoints, String? workRuleId}) =>
      Niveau(
        code: code,
        ordre: ordre,
        libelle: libelle,
        seuilCourses: seuilCourses ?? this.seuilCourses,
        plafondCredit: plafondCredit ?? this.plafondCredit,
        delaiHeures: delaiHeures ?? this.delaiHeures,
        nombreVersements: nombreVersements,
        validationAuto: validationAuto,
        multiplicateurPoints: multiplicateurPoints ?? this.multiplicateurPoints,
        workRuleId: workRuleId ?? this.workRuleId,
      );

  Map<String, Object?> versApi() => {
        'libelle': libelle,
        'seuilCourses': seuilCourses,
        'plafondCredit': plafondCredit,
        'delaiHeures': delaiHeures,
        'nombreVersements': nombreVersements,
        'validationAuto': validationAuto,
        'multiplicateurPoints': multiplicateurPoints,
        'workRuleId': (workRuleId ?? '').isEmpty ? null : workRuleId,
      };
}
