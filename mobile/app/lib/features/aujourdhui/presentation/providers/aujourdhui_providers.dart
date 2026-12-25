import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../avance/presentation/providers/avance_providers.dart';
import '../../../changement_numero/presentation/providers/changement_numero_providers.dart';
import '../../../prospection/domain/entities/etape_inscription.dart';
import '../../../prospection/presentation/providers/prospection_providers.dart';
import '../../../recouvrement/presentation/providers/recouvrement_providers.dart';
import '../../../validation_connexion/presentation/providers/validation_connexion_providers.dart';

/// Une file de travail du back-office : combien d'éléments attendent, et depuis quand pour le plus ancien.
class FileATraiter {
  const FileATraiter({required this.nombre, this.plusAncien, this.echeance, this.montant});

  final int nombre;
  final DateTime? plusAncien;

  /// Prochaine expiration (connexions à valider).
  final DateTime? echeance;

  /// Montant cumulé (dettes en retard).
  final int? montant;

  static const vide = FileATraiter(nombre: 0);
}

/// Une file illisible (droits, réseau) ne fait pas échouer l'accueil : elle est simplement absente.
Future<FileATraiter?> _lire(Future<FileATraiter> Function() lecture) async {
  try {
    return await lecture();
  } catch (_) {
    return null;
  }
}

final avancesAValiderProvider = FutureProvider.autoDispose<FileATraiter?>((ref) => _lire(() async {
      final liste = await ref.watch(avancesParStatutProvider('DEMANDEE').future);
      final dates = liste.map((a) => a.demandeeLe).toList()..sort();
      return FileATraiter(nombre: liste.length, plusAncien: dates.firstOrNull);
    }));

final rechargesEnEchecProvider = FutureProvider.autoDispose<FileATraiter?>((ref) => _lire(() async {
      final liste = await ref.watch(avancesParStatutProvider('ECHEC_RECHARGE').future);
      return FileATraiter(nombre: liste.length);
    }));

final connexionsEnAttenteProvider = FutureProvider.autoDispose<FileATraiter?>((ref) => _lire(() async {
      final liste = await ref.watch(connexionsAValiderProvider(true).future);
      final echeances = liste.map((c) => c.expireLe).toList()..sort();
      return FileATraiter(nombre: liste.length, echeance: echeances.firstOrNull);
    }));

final numerosEnAttenteProvider = FutureProvider.autoDispose<FileATraiter?>((ref) async {
  // Réservée aux administrateurs : aux autres, demander la liste ne donnerait qu'un refus.
  if (!(ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false)) return FileATraiter.vide;
  return _lire(() async {
    final liste = await ref.watch(numerosAVerifierProvider.future);
    final echeances = liste.map((n) => n.expireLe).toList()..sort();
    return FileATraiter(nombre: liste.length, echeance: echeances.firstOrNull);
  });
});

final inscriptionsAValiderProvider = FutureProvider.autoDispose<FileATraiter?>((ref) => _lire(() async {
      final chauffeurs = await ref.watch(inscriptionsParEtapeProvider(EtapeInscription.aValider).future);
      final vehicules = await ref.watch(demandesVehiculeParEtapeProvider(EtapeInscription.aValider).future);
      return FileATraiter(nombre: chauffeurs.length + vehicules.length);
    }));

final dettesEnRetardFileProvider = FutureProvider.autoDispose<FileATraiter?>((ref) => _lire(() async {
      final liste = await ref.watch(dettesEnRetardProvider.future);
      return FileATraiter(nombre: liste.length, montant: liste.fold<int>(0, (t, d) => t + d.restant));
    }));

/// Total affiché en pastille sur « Aujourd'hui » : ce qui demande une décision (hors retards, suivis à part).
final totalATraiterProvider = Provider.autoDispose<int>((ref) {
  int n(AsyncValue<FileATraiter?> v) => v.valueOrNull?.nombre ?? 0;
  return n(ref.watch(avancesAValiderProvider)) +
      n(ref.watch(rechargesEnEchecProvider)) +
      n(ref.watch(connexionsEnAttenteProvider)) +
      n(ref.watch(numerosEnAttenteProvider)) +
      n(ref.watch(inscriptionsAValiderProvider));
});

/// Pastille d'un domaine de la navigation.
final compteurDomaineProvider = Provider.autoDispose.family<int, String>((ref, domaine) {
  int n(AsyncValue<FileATraiter?> v) => v.valueOrNull?.nombre ?? 0;
  return switch (domaine) {
    'aujourdhui' => ref.watch(totalATraiterProvider),
    'credit' => n(ref.watch(avancesAValiderProvider)) + n(ref.watch(rechargesEnEchecProvider)),
    'prospection' => n(ref.watch(inscriptionsAValiderProvider)),
    _ => 0,
  };
});
