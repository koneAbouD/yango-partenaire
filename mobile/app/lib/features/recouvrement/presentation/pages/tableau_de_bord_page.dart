import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../providers/recouvrement_providers.dart';

String _taux(double? valeur) => valeur == null ? '—' : '${valeur.toStringAsFixed(1)} %';

/// Indicateurs du recouvrement (administrateur).
class TableauDeBordPage extends ConsumerWidget {
  const TableauDeBordPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final tableau = ref.watch(tableauDeBordProvider);
    return Asynchrone(
      valeur: tableau,
      reessayer: () => ref.invalidate(tableauDeBordProvider),
      donnees: (t) {
        final retards = [
          ('1 à 3 jours', t.retard1a3, Colors.amber),
          ('4 à 15 jours', t.retard4a15, Colors.orange),
          ('16 à 30 jours', t.retard16a30, Colors.deepOrange),
          ('Plus de 30 jours', t.retardPlus30, Colors.red),
        ];
        final maxRetard = retards.fold<int>(1, (m, r) => r.$2 > m ? r.$2 : m);
        final maxDebiteur = t.topDebiteurs.fold<int>(1, (m, d) => d.encours > m ? d.encours : m);
        return ContenuGestion(
          onRefresh: () => ref.refresh(tableauDeBordProvider.future),
          children: [
            GrilleIndicateurs(children: [
              IndicateurGestion(icone: Icons.account_balance_wallet_outlined, libelle: 'Encours total',
                  valeur: fcfa(t.encoursTotal)),
              IndicateurGestion(icone: Icons.warning_amber_rounded, libelle: 'Encours en retard',
                  valeur: fcfa(t.encoursEnRetard), alerte: t.encoursEnRetard > 0),
              IndicateurGestion(icone: Icons.trending_up_rounded, libelle: 'Recouvrement 7 j',
                  valeur: _taux(t.tauxRecouvrement7j)),
              IndicateurGestion(icone: Icons.calendar_month_outlined, libelle: 'Recouvrement 30 j',
                  valeur: _taux(t.tauxRecouvrement30j)),
              IndicateurGestion(icone: Icons.autorenew_rounded, libelle: 'Part retenue auto (30 j)',
                  valeur: _taux(t.partRetenue30j)),
              IndicateurGestion(icone: Icons.schedule_rounded, libelle: 'Délai moyen',
                  valeur: t.delaiMoyenHeures == null ? '—' : '${t.delaiMoyenHeures!.toStringAsFixed(0)} h'),
              IndicateurGestion(icone: Icons.pending_actions_outlined, libelle: 'Avances à valider',
                  valeur: '${t.avancesAValider}'),
              IndicateurGestion(icone: Icons.error_outline_rounded, libelle: 'Recharges en échec (30 j)',
                  valeur: '${t.rechargesEnEchec30j}', alerte: t.rechargesEnEchec30j > 0),
            ]),
            espaceGestion,
            LayoutBuilder(builder: (context, c) {
              final cartes = [
                CarteGestion(
                  titre: 'Retards par ancienneté',
                  sousTitre: 'Montants restant dus',
                  child: Column(children: [
                    for (final (libelle, montant, couleur) in retards)
                      _Barre(libelle: libelle, valeur: fcfa(montant), part: montant / maxRetard, couleur: couleur),
                  ]),
                ),
                CarteGestion(
                  titre: 'Top 10 des débiteurs',
                  sousTitre: 'Encours le plus élevé',
                  child: t.topDebiteurs.isEmpty
                      ? const Text('Aucun encours')
                      : Column(children: [
                          for (final d in t.topDebiteurs)
                            _Barre(libelle: d.nom, valeur: fcfa(d.encours), part: d.encours / maxDebiteur,
                                couleur: Colors.amber),
                        ]),
                ),
              ];
              if (c.maxWidth < 800) {
                return Column(children: [cartes[0], espaceGestion, cartes[1]]);
              }
              return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Expanded(child: cartes[0]),
                const SizedBox(width: 18),
                Expanded(child: cartes[1]),
              ]);
            }),
          ],
        );
      },
    );
  }
}

/// Ligne de graphique en barre : libellé, valeur, barre proportionnelle.
class _Barre extends StatelessWidget {
  const _Barre({required this.libelle, required this.valeur, required this.part, required this.couleur});

  final String libelle;
  final String valeur;
  final double part;
  final MaterialColor couleur;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 7),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          Expanded(child: Text(libelle, overflow: TextOverflow.ellipsis, style: theme.textTheme.bodyMedium)),
          Text(valeur, style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w800)),
        ]),
        const SizedBox(height: 6),
        ClipRRect(
          borderRadius: BorderRadius.circular(6),
          child: LinearProgressIndicator(
            value: part.clamp(0, 1).toDouble(),
            minHeight: 8,
            color: couleur.shade400,
            backgroundColor: scheme.surfaceContainerLow,
          ),
        ),
      ]),
    );
  }
}
