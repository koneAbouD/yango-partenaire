import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/gains.dart';
import '../providers/prospection_providers.dart';

String _moisPrecedent() {
  final maintenant = DateTime.now();
  final precedent = DateTime(maintenant.year, maintenant.month - 1);
  return '${precedent.year}-${precedent.month.toString().padLeft(2, '0')}';
}

/// Relevés mensuels des prospecteurs (administrateur) : calcul, validation, paiement.
class CommissionsPage extends ConsumerStatefulWidget {
  const CommissionsPage({super.key});

  @override
  ConsumerState<CommissionsPage> createState() => _CommissionsPageState();
}

class _CommissionsPageState extends ConsumerState<CommissionsPage> {
  String _mois = _moisPrecedent();

  void _changerMois(int decalage) {
    final p = _mois.split('-');
    final d = DateTime(int.parse(p[0]), int.parse(p[1]) + decalage);
    setState(() => _mois = '${d.year}-${d.month.toString().padLeft(2, '0')}');
  }

  static const _moisNoms = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet', 'août', 'septembre',
    'octobre', 'novembre', 'décembre'];

  String get _libelleMois {
    final p = _mois.split('-');
    return '${_moisNoms[int.parse(p[1]) - 1]} ${p[0]}';
  }

  static (String, MaterialColor) _statut(String s) => switch (s) {
        'CALCULE' => ('Calculé', Colors.orange),
        'VALIDE' => ('Validé', Colors.blue),
        'PAYE' => ('Payé', Colors.green),
        _ => (s, Colors.grey),
      };

  @override
  Widget build(BuildContext context) {
    final releves = ref.watch(relevesDuMoisProvider(_mois));
    final prospecteurs = {for (final p in ref.watch(prospecteursProvider).valueOrNull ?? const <Prospecteur>[]) p.id: p.nom};
    final repository = ref.read(prospectionRepositoryProvider);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Asynchrone(
      valeur: releves,
      reessayer: () => ref.invalidate(relevesDuMoisProvider(_mois)),
      donnees: (liste) {
        final total = liste.fold<int>(0, (s, r) => s + r.total);
        final aPayer = liste.where((r) => r.statut == 'VALIDE').fold<int>(0, (s, r) => s + r.total);
        return ContenuGestion(
          onRefresh: () => ref.refresh(relevesDuMoisProvider(_mois).future),
          children: [
            CartePremium(
              child: Wrap(spacing: 12, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
                IconButton.filledTonal(
                    tooltip: 'Mois précédent', onPressed: () => _changerMois(-1), icon: const Icon(Icons.chevron_left)),
                SizedBox(
                  width: 170,
                  child: Text(_libelleMois,
                      key: const Key('mois-commissions'),
                      textAlign: TextAlign.center,
                      style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
                ),
                IconButton.filledTonal(
                    tooltip: 'Mois suivant', onPressed: () => _changerMois(1), icon: const Icon(Icons.chevron_right)),
                const SizedBox(width: 8),
                FilledButton.icon(
                  icon: const Icon(Icons.calculate_outlined),
                  label: const Text('Calculer'),
                  onPressed: () async {
                    if (await executer(context, () => repository.calculerCommissions(_mois).ouEchec(),
                        succes: 'Relevés de $_mois calculés')) {
                      ref.invalidate(relevesDuMoisProvider(_mois));
                    }
                  },
                ),
                Text('Recalculer n\'écrase pas un relevé validé ou payé.',
                    style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
              ]),
            ),
            if (liste.isNotEmpty) ...[
              espaceGestion,
              GrilleIndicateurs(children: [
                IndicateurGestion(icone: Icons.receipt_long_outlined, libelle: 'Relevés', valeur: '${liste.length}'),
                IndicateurGestion(icone: Icons.payments_outlined, libelle: 'Total du mois', valeur: fcfa(total)),
                IndicateurGestion(icone: Icons.pending_actions_outlined, libelle: 'Validé, à payer', valeur: fcfa(aPayer)),
              ]),
            ],
            espaceGestion,
            if (liste.isEmpty)
              const ListeGestion(titre: 'Relevés', vide: 'Aucun relevé pour ce mois', lignes: [])
            else
              CarteGestion(
                titre: 'Relevés',
                sousTitre: 'Dépliez un relevé pour voir ses lignes',
                padding: const EdgeInsets.only(bottom: 8),
                child: Column(children: [
                  for (final r in liste)
                    Theme(
                      data: theme.copyWith(dividerColor: Colors.transparent),
                      child: ExpansionTile(
                        tilePadding: const EdgeInsets.symmetric(horizontal: 20),
                        leading: AvatarInitiales(prospecteurs[r.prospecteurId] ?? '?'),
                        title: Text('${prospecteurs[r.prospecteurId] ?? r.prospecteurId} · ${fcfa(r.total)}',
                            style: const TextStyle(fontWeight: FontWeight.w700)),
                        subtitle: Align(
                          alignment: Alignment.centerLeft,
                          child: PastilleStatutPremium(texte: _statut(r.statut).$1, couleur: _statut(r.statut).$2),
                        ),
                        trailing: _Actions(releve: r, mois: _mois),
                        children: [
                          for (final l in r.lignes)
                            ListTile(
                              dense: true,
                              contentPadding: const EdgeInsets.symmetric(horizontal: 32),
                              title: Text(l.libelle),
                              subtitle: Text(l.detail ?? ''),
                              trailing: Text(fcfa(l.montant), style: const TextStyle(fontWeight: FontWeight.w700)),
                            ),
                        ],
                      ),
                    ),
                ]),
              ),
          ],
        );
      },
    );
  }
}

class _Actions extends ConsumerWidget {
  const _Actions({required this.releve, required this.mois});

  final Releve releve;
  final String mois;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final repository = ref.read(prospectionRepositoryProvider);
    return switch (releve.statut) {
      'CALCULE' => TextButton(
          onPressed: () async {
            if (await executer(context, () => repository.validerReleve(releve.id).ouEchec(), succes: 'Relevé validé')) {
              ref.invalidate(relevesDuMoisProvider(mois));
            }
          },
          child: const Text('Valider'),
        ),
      'VALIDE' when releve.total > 0 => TextButton(
          onPressed: () async {
            final canal = await ouvrirFeuillePremium<String>(
              context,
              cle: const Key('feuille-paiement-releve'),
              titre: 'Payer par',
              contenu: (feuille) => [
                CarteListe(children: [
                  for (final (code, libelle) in const [
                    ('ESPECES', 'Espèces'),
                    ('WAVE', 'Wave'),
                    ('ORANGE', 'Orange'),
                    ('MTN', 'MTN'),
                    ('MOOV', 'Moov'),
                  ])
                    LignePremium(
                      icone: code == 'ESPECES' ? Icons.payments_outlined : Icons.phone_iphone_rounded,
                      titre: libelle,
                      trailing: const Icon(Icons.chevron_right_rounded),
                      onTap: () => Navigator.pop(feuille, code),
                    ),
                ]),
              ],
            );
            if (canal == null || !context.mounted) return;
            if (await executer(context, () => repository.payerReleve(releve.id, canal, null).ouEchec(),
                succes: 'Paiement enregistré')) {
              ref.invalidate(relevesDuMoisProvider(mois));
            }
          },
          child: const Text('Payer'),
        ),
      _ => const SizedBox.shrink(),
    };
  }
}
