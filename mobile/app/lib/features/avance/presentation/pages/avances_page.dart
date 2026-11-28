import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../domain/entities/avance.dart';
import '../providers/avance_providers.dart';
import '../widgets/pastille_statut.dart';

/// File de validation, recharges en cours et recharges en échec (back-office).
class AvancesPage extends StatefulWidget {
  const AvancesPage({super.key});

  @override
  State<AvancesPage> createState() => _AvancesPageState();
}

class _AvancesPageState extends State<AvancesPage> {
  String _statut = 'DEMANDEE';

  @override
  Widget build(BuildContext context) => Column(children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(28, 0, 28, 8),
          child: Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: largeurMaxGestion),
              child: Align(
                alignment: Alignment.centerLeft,
                child: FiltresGestion<String>(
                  options: const [
                    ('DEMANDEE', 'À valider'),
                    ('RECHARGE_EN_COURS', 'Recharges en cours'),
                    ('ECHEC_RECHARGE', 'En échec'),
                  ],
                  selection: _statut,
                  onChanged: (s) => setState(() => _statut = s),
                ),
              ),
            ),
          ),
        ),
        Expanded(child: _ListeAvances(key: ValueKey(_statut), statut: _statut, actions: _statut == 'DEMANDEE')),
      ]);
}

class _ListeAvances extends ConsumerWidget {
  const _ListeAvances({super.key, required this.statut, this.actions = false});

  final String statut;
  final bool actions;

  Future<void> _valider(BuildContext context, WidgetRef ref, Avance a) async {
    final ok = await executer(context, () => ref.read(avanceRepositoryProvider).valider(a.id).ouEchec(),
        succes: 'Avance validée');
    if (ok) ref.invalidate(avancesParStatutProvider);
  }

  Future<void> _refuser(BuildContext context, WidgetRef ref, Avance a) async {
    final motif = await demanderTexte(context, titre: 'Refuser l\'avance', libelle: 'Motif du refus');
    if (motif == null || !context.mounted) return;
    final ok = await executer(context, () => ref.read(avanceRepositoryProvider).refuser(a.id, motif).ouEchec(),
        succes: 'Avance refusée');
    if (ok) ref.invalidate(avancesParStatutProvider);
  }

  static String get _vide => 'Rien à afficher';

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final avances = ref.watch(avancesParStatutProvider(statut));
    final scheme = Theme.of(context).colorScheme;
    return Asynchrone(
      valeur: avances,
      reessayer: () => ref.invalidate(avancesParStatutProvider(statut)),
      donnees: (liste) => ContenuGestion(
        onRefresh: () => ref.refresh(avancesParStatutProvider(statut).future),
        children: [
          ListeGestion(
            titre: switch (statut) {
              'DEMANDEE' => 'Demandes à valider',
              'RECHARGE_EN_COURS' => 'Recharges en cours chez Yango',
              _ => 'Recharges en échec',
            },
            sousTitre: liste.isEmpty ? null : '${liste.length} avance${liste.length > 1 ? 's' : ''}',
            vide: _vide,
            lignes: [
              for (final a in liste)
                LigneGestion(
                  avatar: AvatarInitiales(
                    '',
                    icone: statut == 'ECHEC_RECHARGE' ? Icons.error_outline_rounded : Icons.bolt_rounded,
                    couleur: statut == 'ECHEC_RECHARGE' ? scheme.errorContainer : null,
                  ),
                  titre: fcfa(a.montant),
                  badge: actions ? null : PastilleStatut(a.statut),
                  sousTitre: [
                    'Niveau ${niveau(a.niveau)}',
                    'demandée le ${dateHeure(a.demandeeLe)}',
                    if (a.demandeePar != null) 'par ${a.demandeePar}',
                    if (a.premiereValidationPar != null) '1re validation : ${a.premiereValidationPar}',
                    if (a.motifEchec != null) a.motifEchec!,
                  ].join(' · '),
                  onTap: () => context.go('/gestion/chauffeurs/${a.chauffeurId}'),
                  trailing: actions
                      ? Wrap(spacing: 8, children: [
                          OutlinedButton.icon(
                            onPressed: () => _refuser(context, ref, a),
                            icon: Icon(Icons.close_rounded, size: 18, color: scheme.error),
                            label: Text('Refuser', style: TextStyle(color: scheme.error)),
                          ),
                          FilledButton.icon(
                            onPressed: () => _valider(context, ref, a),
                            icon: const Icon(Icons.check_rounded, size: 18),
                            label: const Text('Valider'),
                          ),
                        ])
                      : null,
                ),
            ],
          ),
          if (actions) ...[
            espaceGestion,
            const NoteGestion('Au-delà du seuil de double validation, une seconde personne confirme la demande avant la '
                'recharge chez Yango.'),
          ],
        ],
      ),
    );
  }
}
