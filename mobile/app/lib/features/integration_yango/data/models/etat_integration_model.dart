import '../../domain/entities/etat_integration.dart';

DateTime? _date(Object? v) => v == null ? null : DateTime.parse(v as String).toLocal();

class EtatIntegrationModel extends EtatIntegration {
  const EtatIntegrationModel({required super.flux, required super.operations});

  factory EtatIntegrationModel.fromJson(Map<String, dynamic> j) => EtatIntegrationModel(
        flux: ((j['flux'] ?? const []) as List).map((e) => e as Map<String, dynamic>).map((f) => EtatSynchronisation(
              flux: f['flux'] as String,
              dernierSucces: _date(f['dernierSucces']),
              derniereErreur: f['derniereErreur'] as String?,
              derniereErreurLe: _date(f['derniereErreurLe']),
            )).toList(),
        operations: ((j['operationsAQuestionner'] ?? const []) as List)
            .map((e) => e as Map<String, dynamic>)
            .map((o) => OperationYango(
                  id: o['id'] as String,
                  type: o['type'] as String,
                  statut: o['statut'] as String,
                  creeLe: _date(o['creeLe'])!,
                  alerteEmise: (o['alerteEmise'] ?? false) as bool,
                  montant: (o['montant'] as num?)?.toInt(),
                  derniereErreur: o['derniereErreur'] as String?,
                ))
            .toList(),
      );
}
