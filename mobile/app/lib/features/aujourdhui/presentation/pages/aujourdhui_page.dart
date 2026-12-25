import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../avance/presentation/providers/avance_providers.dart';
import '../../../changement_numero/presentation/providers/changement_numero_providers.dart';
import '../../../prospection/presentation/providers/prospection_providers.dart';
import '../../../recouvrement/presentation/providers/recouvrement_providers.dart';
import '../../../validation_connexion/presentation/providers/validation_connexion_providers.dart';
import '../providers/aujourdhui_providers.dart';

/// Accueil du back-office : ce qui attend une décision, chaque file avec son action. Les chiffres du crédit
/// (administrateur) en tête.
class AujourdhuiPage extends ConsumerWidget {
  const AujourdhuiPage({super.key});

  Future<void> _rafraichir(WidgetRef ref) async {
    ref
      ..invalidate(avancesParStatutProvider)
      ..invalidate(connexionsAValiderProvider)
      ..invalidate(numerosAVerifierProvider)
      ..invalidate(inscriptionsParEtapeProvider)
      ..invalidate(demandesVehiculeParEtapeProvider)
      ..invalidate(dettesEnRetardProvider)
      ..invalidate(tableauDeBordProvider);
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final session = ref.watch(sessionProvider).valueOrNull;
    final admin = session?.estAdmin ?? false;
    final prenom = (session?.nom ?? '').trim().split(RegExp(r'\s+')).first;
    final files = [
      (ref.watch(avancesAValiderProvider), _Tache.avances),
      (ref.watch(connexionsEnAttenteProvider), _Tache.connexions),
      (ref.watch(numerosEnAttenteProvider), _Tache.numeros),
      (ref.watch(rechargesEnEchecProvider), _Tache.echecs),
      (ref.watch(inscriptionsAValiderProvider), _Tache.inscriptions),
      (ref.watch(dettesEnRetardFileProvider), _Tache.retards),
    ];
    final chargement = files.any((f) => f.$1.isLoading && !f.$1.hasValue);
    final aTraiter = [
      for (final (valeur, tache) in files)
        if ((valeur.valueOrNull?.nombre ?? 0) > 0) (valeur.value!, tache),
    ];

    return ContenuGestion(
      onRefresh: () => _rafraichir(ref),
      children: [
        Row(crossAxisAlignment: CrossAxisAlignment.end, children: [
          Expanded(
            child: Text(prenom.isEmpty ? 'Bonjour' : 'Bonjour $prenom',
                style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w700)),
          ),
          Text(jourEnLettres(DateTime.now()), style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
        ]),
        const SizedBox(height: 14),
        if (admin) ...[const _ChiffresCredit(), espaceGestion],
        if (chargement)
          const LinearProgressIndicator(minHeight: 2)
        else
          ListeGestion(
            key: const Key('a-traiter'),
            titre: 'À traiter',
            sousTitre: aTraiter.isEmpty ? null : 'Les files les plus urgentes d\'abord',
            vide: 'Tout est à jour. Rien n\'attend de décision.',
            lignes: [for (final (file, tache) in aTraiter) _LigneTache(tache: tache, file: file)],
          ),
      ],
    );
  }
}

enum _Tache {
  avances(Icons.bolt_rounded, '/gestion/avances', 'Traiter'),
  connexions(Icons.phonelink_lock_outlined, '/gestion/connexions', 'Valider'),
  numeros(Icons.phone_iphone_rounded, '/gestion/numeros', 'Vérifier'),
  echecs(Icons.error_outline_rounded, '/gestion/avances?statut=ECHEC_RECHARGE', 'Vérifier'),
  inscriptions(Icons.how_to_reg_outlined, '/gestion/inscriptions', 'Ouvrir'),
  retards(Icons.assignment_late_outlined, '/gestion/recouvrement', 'Relancer');

  const _Tache(this.icone, this.chemin, this.action);

  final IconData icone;
  final String chemin;
  final String action;

  String titre(int n) {
    final s = n > 1 ? 's' : '';
    return switch (this) {
      avances => '$n avance$s à valider',
      connexions => '$n connexion$s sur un nouveau téléphone',
      numeros => '$n changement$s de numéro à vérifier',
      echecs => '$n recharge$s Yango en échec',
      inscriptions => '$n inscription$s à valider',
      retards => '$n dette$s en retard',
    };
  }

  String? detail(FileATraiter f) => switch (this) {
        avances => f.plusAncien == null ? null : 'La plus ancienne ${depuis(f.plusAncien!)}',
        connexions || numeros => f.echeance == null
            ? null
            : f.echeance!.isBefore(DateTime.now())
                ? 'Délai dépassé'
                : 'La première expire dans ${duree(f.echeance!.difference(DateTime.now()))}',
        echecs => 'À vérifier avant toute nouvelle recharge',
        inscriptions => 'Chauffeurs et véhicules des prospecteurs',
        retards => f.montant == null ? null : '${fcfa(f.montant!)} restant dus',
      };
}

class _LigneTache extends StatelessWidget {
  const _LigneTache({required this.tache, required this.file});

  final _Tache tache;
  final FileATraiter file;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final (fond, encre) = switch (tache) {
      _Tache.echecs || _Tache.retards => (scheme.errorContainer, scheme.onErrorContainer),
      _Tache.connexions || _Tache.numeros => (scheme.tertiaryContainer, scheme.onTertiaryContainer),
      _ => (scheme.primaryContainer, scheme.onPrimaryContainer),
    };
    return LigneGestion(
      key: Key('tache-${tache.name}'),
      avatar: Container(
        width: 38,
        height: 38,
        decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(10)),
        child: Icon(tache.icone, size: 20, color: encre),
      ),
      titre: tache.titre(file.nombre),
      sousTitre: tache.detail(file),
      onTap: () => context.go(tache.chemin),
      trailing: OutlinedButton(onPressed: () => context.go(tache.chemin), child: Text(tache.action)),
    );
  }
}

/// Chiffres clés du crédit (tableau de bord, administrateur).
class _ChiffresCredit extends ConsumerWidget {
  const _ChiffresCredit();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final tableau = ref.watch(tableauDeBordProvider).valueOrNull;
    if (tableau == null) return const SizedBox.shrink();
    String taux(double? t) => t == null ? '—' : '${t.toStringAsFixed(1)} %';
    return GrilleIndicateurs(largeurMin: 180, children: [
      IndicateurGestion(icone: Icons.account_balance_wallet_outlined, libelle: 'Encours', valeur: fcfa(tableau.encoursTotal)),
      IndicateurGestion(
          icone: Icons.schedule_rounded,
          libelle: 'En retard',
          valeur: fcfa(tableau.encoursEnRetard),
          alerte: tableau.encoursEnRetard > 0),
      IndicateurGestion(icone: Icons.trending_up_rounded, libelle: 'Recouvré sur 7 jours', valeur: taux(tableau.tauxRecouvrement7j)),
      IndicateurGestion(
          icone: Icons.sync_problem_rounded,
          libelle: 'Recharges en échec (30 j)',
          valeur: '${tableau.rechargesEnEchec30j}',
          alerte: tableau.rechargesEnEchec30j > 0),
    ]);
  }
}
