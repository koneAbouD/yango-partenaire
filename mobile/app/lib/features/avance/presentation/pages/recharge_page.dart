import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/network/api_client.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../situation/presentation/providers/situation_providers.dart';
import '../../domain/entities/avance.dart';
import '../providers/avance_providers.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/ui_premium.dart';

const _montantMinimum = 500;
const _suggestions = [2000, 5000, 10000, 20000];

/// Demande de recharge : montant borné par le crédit disponible.
class RechargePage extends ConsumerStatefulWidget {
  const RechargePage({super.key});

  @override
  ConsumerState<RechargePage> createState() => _RechargePageState();
}

class _RechargePageState extends ConsumerState<RechargePage> {
  final _montant = TextEditingController();

  /// Conservée pendant tout l'écran : une nouvelle tentative après une coupure ne crée pas de doublon.
  final _cle = ApiClient.nouvelleCle();
  bool _envoi = false;

  @override
  void dispose() {
    _montant.dispose();
    super.dispose();
  }

  String? _valider(int? montant, int disponible) {
    if (montant == null) return 'Saisissez un montant';
    if (montant < _montantMinimum) return 'Minimum ${fcfa(_montantMinimum)}';
    if (montant > disponible) return 'Maximum ${fcfa(disponible)}';
    return null;
  }

  Future<void> _envoyer(int montant) async {
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.bolt_rounded),
        title: const Text('Confirmer la recharge'),
        content: Text('Recharger votre solde Yango de ${fcfa(montant)} ? '
            'Ce montant sera à rembourser selon votre échéancier.', textAlign: TextAlign.center),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Confirmer')),
        ],
      ),
    );
    if (confirme != true || !mounted) return;
    setState(() => _envoi = true);
    Avance? avance;
    final ok = await executer(context, () async {
      avance = await ref.read(avanceRepositoryProvider).demander(montant, cle: _cle).ouEchec();
    });
    if (!mounted) return;
    setState(() => _envoi = false);
    if (ok && avance != null) {
      ref.invalidate(maSituationProvider);
      context.pushReplacement('/chauffeur/avances/${avance!.id}');
    }
  }

  @override
  Widget build(BuildContext context) {
    final situation = ref.watch(maSituationProvider);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Scaffold(
      appBar: const AppHeader(title: 'Demander une recharge'),
      body: Asynchrone(
        valeur: situation,
        reessayer: () => ref.invalidate(maSituationProvider),
        donnees: (s) {
          final saisi = int.tryParse(_montant.text);
          final erreur = _montant.text.isEmpty ? null : _valider(saisi, s.creditDisponible);
          final suggestions = [
            for (final m in _suggestions.where((m) => m <= s.creditDisponible)) (fcfa(m), m),
            if (s.creditDisponible >= _montantMinimum) ('Maximum', s.creditDisponible),
          ];
          return ListView(padding: const EdgeInsets.fromLTRB(16, 4, 16, 24), children: [
            CarteVedette(
              child: ChiffreVedette(
                libelle: 'Crédit disponible',
                valeur: fcfa(s.creditDisponible),
                detail: 'Plafond ${fcfa(s.plafond)} · minimum ${fcfa(_montantMinimum)} par recharge',
              ),
            ),
            const SizedBox(height: 22),
            const TitreSection('Montant de la recharge'),
            CartePremium(
              child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                TextField(
                  key: const Key('champ-montant'),
                  controller: _montant,
                  keyboardType: TextInputType.number,
                  textAlign: TextAlign.center,
                  inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                  style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 0.5),
                  decoration: decorationChampPremium(context, hint: '0', erreur: erreur, suffixeTexte: 'FCFA'),
                  onChanged: (_) => setState(() {}),
                ),
                if (suggestions.isNotEmpty) ...[
                  const SizedBox(height: 14),
                  Wrap(spacing: 8, runSpacing: 8, children: [
                    for (final (libelle, valeur) in suggestions)
                      ChoiceChip(
                        label: Text(libelle),
                        selected: saisi == valeur,
                        showCheckmark: false,
                        shape: const StadiumBorder(),
                        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                        backgroundColor: scheme.surfaceContainerLowest,
                        selectedColor: scheme.primaryContainer,
                        labelStyle: TextStyle(
                          fontWeight: FontWeight.w600,
                          color: saisi == valeur ? scheme.onPrimaryContainer : scheme.onSurface,
                        ),
                        onSelected: (_) => setState(() => _montant.text = '$valeur'),
                      ),
                  ]),
                ],
              ]),
            ),
            const SizedBox(height: 14),
            Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.info_outline_rounded, size: 18, color: scheme.onSurfaceVariant),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  s.retenueAutomatiqueActive
                      ? 'Le montant est crédité sur votre solde Yango et remboursé selon votre échéancier, par '
                          'retenue automatique sur vos gains.'
                      : 'Le montant est crédité sur votre solde Yango et remboursé selon votre échéancier.',
                  style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
                ),
              ),
            ]),
            const SizedBox(height: 24),
            FilledButton(
              key: const Key('bouton-envoyer'),
              onPressed: _envoi || saisi == null || _valider(saisi, s.creditDisponible) != null
                  ? null
                  : () => _envoyer(saisi),
              style: styleBoutonPrincipal(),
              child: contenuBouton(context, 'Demander la recharge', icone: Icons.bolt_rounded, occupe: _envoi),
            ),
          ]);
        },
      ),
    );
  }
}
