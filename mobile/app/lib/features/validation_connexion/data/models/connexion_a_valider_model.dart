import '../../domain/entities/connexion_a_valider.dart';

class ConnexionAValiderModel extends ConnexionAValider {
  const ConnexionAValiderModel({
    required super.id,
    required super.nom,
    required super.telephone,
    required super.chauffeur,
    required super.creeLe,
    required super.expireLe,
    super.appareil,
    super.codeOublie,
    super.ancienTelephone,
  });

  factory ConnexionAValiderModel.fromJson(Map<String, dynamic> j) => ConnexionAValiderModel(
        id: j['id'] as String,
        nom: j['nom'] as String,
        telephone: j['telephone'] as String,
        chauffeur: j['role'] == 'CHAUFFEUR',
        appareil: j['appareil'] as String?,
        creeLe: DateTime.parse(j['creeLe'] as String).toLocal(),
        expireLe: DateTime.parse(j['expireLe'] as String).toLocal(),
        codeOublie: j['motif'] == 'CODE_OUBLIE',
        ancienTelephone: j['motif'] == 'ANCIEN_TELEPHONE',
      );
}
