import '../../domain/entities/session_appareil.dart';

class SessionAppareilModel extends SessionAppareil {
  const SessionAppareilModel({
    required super.id,
    required super.active,
    required super.creeLe,
    required super.utiliseeLe,
    required super.expireLe,
    super.appareil,
    super.revoqueeLe,
    super.motifRevocation,
  });

  factory SessionAppareilModel.fromJson(Map<String, dynamic> j) {
    DateTime? dateOuNull(Object? v) => v == null ? null : DateTime.parse(v as String);
    return SessionAppareilModel(
      id: j['id'] as String,
      appareil: j['appareil'] as String?,
      active: j['active'] as bool,
      creeLe: DateTime.parse(j['creeLe'] as String),
      utiliseeLe: DateTime.parse(j['utiliseeLe'] as String),
      expireLe: DateTime.parse(j['expireLe'] as String),
      revoqueeLe: dateOuNull(j['revoqueeLe']),
      motifRevocation: j['motifRevocation'] as String?,
    );
  }
}
