import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../chauffeur/presentation/providers/chauffeur_providers.dart';
import '../../domain/entities/avance.dart';
import '../../domain/entities/statut_avance.dart';
import '../providers/avance_providers.dart';
import '../widgets/pastille_statut.dart';

const _statuts = [
  ('DEMANDEE', 'À valider'),
  ('RECHARGE_EN_COURS', 'Recharges en cours'),
  ('ECHEC_RECHARGE', 'En échec'),
];

/// Largeur à partir de laquelle la liste s'accompagne du panneau de détail.
const _largeurListeDetail = 1000.0;

/// Avances (back-office) en liste et détail : la file à gauche, l'avance choisie à droite avec la situation du
/// chauffeur et les décisions. Au clavier : ↑ ↓ pour choisir, V pour valider, R pour refuser. Sur un écran étroit,
/// les décisions restent sur chaque ligne.
class AvancesPage extends ConsumerStatefulWidget {
  const AvancesPage({super.key});

  @override
  ConsumerState<AvancesPage> createState() => _AvancesPageState();
}

class _AvancesPageState extends ConsumerState<AvancesPage> {
  String? _statut;
  String? _choisie;
  final _focus = FocusNode(debugLabel: 'avances');

  @override
  void dispose() {
    _focus.dispose();
    super.dispose();
  }

  String get statut {
    final demande = GoRouterState.of(context).uri.queryParameters['statut'];
    return _statut ?? (_statuts.any((s) => s.$1 == demande) ? demande! : 'DEMANDEE');
  }

  Future<void> _valider(Avance a) async {
    final ok = await executer(context, () => ref.read(avanceRepositoryProvider).valider(a.id).ouEchec(),
        succes: 'Avance validée');
    if (ok) _apresDecision();
  }

  Future<void> _refuser(Avance a) async {
    final motif = await demanderTexte(context, titre: 'Refuser l\'avance', libelle: 'Motif du refus');
    if (motif == null || !mounted) return;
    final ok = await executer(context, () => ref.read(avanceRepositoryProvider).refuser(a.id, motif).ouEchec(),
        succes: 'Avance refusée');
    if (ok) _apresDecision();
  }

  /// La ligne traitée quitte la file : la suivante prend sa place.
  void _apresDecision() {
    setState(() => _choisie = null);
    ref.invalidate(avancesParStatutProvider);
    _focus.requestFocus();
  }

  KeyEventResult _clavier(KeyEvent evenement, List<Avance> liste, Avance? choisie) {
    if (evenement is! KeyDownEvent || liste.isEmpty) return KeyEventResult.ignored;
    final i = choisie == null ? -1 : liste.indexOf(choisie);
    final touche = evenement.logicalKey;
    if (touche == LogicalKeyboardKey.arrowDown || touche == LogicalKeyboardKey.arrowUp) {
      final suivant = (i + (touche == LogicalKeyboardKey.arrowDown ? 1 : -1)).clamp(0, liste.length - 1);
      setState(() => _choisie = liste[suivant].id);
      return KeyEventResult.handled;
    }
    if (choisie != null && choisie.statut == StatutAvance.demandee) {
      if (touche == LogicalKeyboardKey.keyV) {
        _valider(choisie);
        return KeyEventResult.handled;
      }
      if (touche == LogicalKeyboardKey.keyR) {
        _refuser(choisie);
        return KeyEventResult.handled;
      }
    }
    return KeyEventResult.ignored;
  }

  @override
  Widget build(BuildContext context) {
    final statut = this.statut;
    final avances = ref.watch(avancesParStatutProvider(statut));
    return Column(children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(28, 0, 28, 10),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: largeurMaxGestion),
            child: Align(
              alignment: Alignment.centerLeft,
              child: FiltresGestion<String>(
                options: [
                  for (final (code, libelle) in _statuts)
                    (code, _avecCompte(libelle, ref.watch(avancesParStatutProvider(code)).valueOrNull?.length)),
                ],
                selection: statut,
                onChanged: (s) => setState(() {
                  _statut = s;
                  _choisie = null;
                }),
              ),
            ),
          ),
        ),
      ),
      Expanded(
        child: Asynchrone(
          valeur: avances,
          reessayer: () => ref.invalidate(avancesParStatutProvider(statut)),
          donnees: (liste) => LayoutBuilder(builder: (context, contraintes) {
            final double contenu = contraintes.maxWidth.clamp(0, largeurMaxGestion + 56).toDouble();
            final double avecDetail = contenu - 56;
            final double largeurDetail = avecDetail < _largeurListeDetail ? 0 : 360;
            final choisie = largeurDetail == 0
                ? null
                : liste.where((a) => a.id == _choisie).firstOrNull ?? liste.firstOrNull;
            final file = _File(
              statut: statut,
              liste: liste,
              choisie: choisie,
              actionsSurLigne: largeurDetail == 0 && statut == 'DEMANDEE',
              onChoisir: (a) {
                if (largeurDetail == 0) {
                  context.go('/gestion/chauffeurs/${a.chauffeurId}');
                } else {
                  setState(() => _choisie = a.id);
                  _focus.requestFocus();
                }
              },
              onValider: _valider,
              onRefuser: _refuser,
            );
            if (largeurDetail == 0) return file;
            return Focus(
              focusNode: _focus,
              autofocus: true,
              onKeyEvent: (_, e) => _clavier(e, liste, choisie),
              child: Center(
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: largeurMaxGestion + 56),
                  child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Expanded(child: file),
                    Padding(
                      padding: const EdgeInsets.fromLTRB(0, 8, 28, 24),
                      child: SizedBox(
                        width: largeurDetail,
                        child: AnimatedSwitcher(
                          duration: const Duration(milliseconds: 180),
                          child: choisie == null
                              ? const SizedBox.shrink()
                              : _DetailAvance(
                                  key: ValueKey(choisie.id),
                                  avance: choisie,
                                  onValider: () => _valider(choisie),
                                  onRefuser: () => _refuser(choisie),
                                ),
                        ),
                      ),
                    ),
                  ]),
                ),
              ),
            );
          }),
        ),
      ),
    ]);
  }

  static String _avecCompte(String libelle, int? n) => n == null || n == 0 ? libelle : '$libelle · $n';
}

class _File extends ConsumerWidget {
  const _File({
    required this.statut,
    required this.liste,
    required this.choisie,
    required this.actionsSurLigne,
    required this.onChoisir,
    required this.onValider,
    required this.onRefuser,
  });

  final String statut;
  final List<Avance> liste;
  final Avance? choisie;
  final bool actionsSurLigne;
  final ValueChanged<Avance> onChoisir;
  final ValueChanged<Avance> onValider;
  final ValueChanged<Avance> onRefuser;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final scheme = Theme.of(context).colorScheme;
    final enFile = statut == 'DEMANDEE';
    return ContenuGestion(
      onRefresh: () => ref.refresh(avancesParStatutProvider(statut).future),
      children: [
        ListeGestion(
          titre: switch (statut) {
            'DEMANDEE' => 'Demandes à valider',
            'RECHARGE_EN_COURS' => 'Recharges en cours chez Yango',
            _ => 'Recharges en échec',
          },
          sousTitre: liste.isEmpty
              ? null
              : '${liste.length} avance${liste.length > 1 ? 's' : ''}'
                  '${enFile && !actionsSurLigne ? ' · ↑ ↓ pour choisir, V valider, R refuser' : ''}',
          vide: switch (statut) {
            'DEMANDEE' => 'Aucune demande à valider.',
            'RECHARGE_EN_COURS' => 'Aucune recharge en cours.',
            _ => 'Aucune recharge en échec.',
          },
          lignes: [
            for (final a in liste)
              LigneGestion(
                key: Key('avance-${a.id}'),
                choisie: a == choisie,
                avatar: AvatarInitiales(
                  '',
                  icone: statut == 'ECHEC_RECHARGE' ? Icons.error_outline_rounded : Icons.bolt_rounded,
                  couleur: statut == 'ECHEC_RECHARGE' ? scheme.errorContainer : null,
                ),
                titre: fcfa(a.montant),
                badge: enFile ? null : PastilleStatut(a.statut),
                sousTitre: [
                  'Niveau ${niveau(a.niveau)}',
                  'demandée ${depuis(a.demandeeLe)}',
                  if (a.demandeePar != null) 'par ${a.demandeePar}',
                  if (a.premiereValidationPar != null) '1re validation : ${a.premiereValidationPar}',
                  if (a.motifEchec != null) a.motifEchec!,
                ].join(' · '),
                onTap: () => onChoisir(a),
                trailing: actionsSurLigne
                    ? Wrap(spacing: 8, children: [
                        OutlinedButton(onPressed: () => onRefuser(a), child: const Text('Refuser')),
                        FilledButton(onPressed: () => onValider(a), child: const Text('Valider')),
                      ])
                    : null,
              ),
          ],
        ),
        if (enFile) ...[
          espaceGestion,
          const NoteGestion('Au-delà du seuil de double validation, une seconde personne confirme la demande avant la '
              'recharge chez Yango.'),
        ],
      ],
    );
  }
}

/// Panneau de détail : l'avance, la situation du chauffeur, les décisions.
class _DetailAvance extends ConsumerWidget {
  const _DetailAvance({super.key, required this.avance, required this.onValider, required this.onRefuser});

  final Avance avance;
  final VoidCallback onValider;
  final VoidCallback onRefuser;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final a = avance;
    final fiche = ref.watch(ficheChauffeurProvider(a.chauffeurId));
    final enFile = a.statut == StatutAvance.demandee;
    Widget ligne(String libelle, String valeur, {Color? couleur}) => Padding(
          padding: const EdgeInsets.symmetric(vertical: 5),
          child: Row(children: [
            Expanded(child: Text(libelle, style: TextStyle(color: scheme.onSurfaceVariant))),
            Text(valeur, style: TextStyle(fontWeight: FontWeight.w600, color: couleur)),
          ]),
        );

    return CarteGestion(
      key: const Key('detail-avance'),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          Expanded(child: Text(fcfa(a.montant), style: theme.textTheme.headlineSmall)),
          PastilleStatut(a.statut),
        ]),
        const SizedBox(height: 4),
        Text(
          'Demandée le ${dateHeure(a.demandeeLe)}${a.demandeePar == null ? '' : ' par ${a.demandeePar}'}',
          style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant),
        ),
        if (a.motifEchec != null) ...[
          const SizedBox(height: 10),
          Text(a.motifEchec!, style: TextStyle(color: scheme.error)),
        ],
        const SizedBox(height: 14),
        const Divider(),
        const SizedBox(height: 10),
        switch (fiche) {
          AsyncData(value: (final c, final s, _)) => Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              Row(children: [
                AvatarInitiales(c.nomComplet),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(c.nomComplet, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
                    Text('${c.telephone ?? ''} · niveau ${niveau(s.niveau)}',
                        style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                  ]),
                ),
              ]),
              const SizedBox(height: 10),
              ligne('Crédit disponible', fcfa(s.creditDisponible),
                  couleur: s.creditDisponible < a.montant && enFile ? scheme.error : null),
              ligne('Encours', fcfa(s.encours)),
              ligne('Plafond', fcfa(s.plafond)),
              if (s.enAttente > 0) ligne('Déjà en attente', fcfa(s.enAttente)),
              const SizedBox(height: 8),
              if (enFile)
                _Verdict(
                  ok: !s.bloque,
                  texte: s.bloque ? 'Bloqué : ${s.motifsBlocage.join(' ; ')}' : 'Dans les règles de crédit',
                ),
            ]),
          AsyncError() => Text('Situation du chauffeur indisponible.', style: TextStyle(color: scheme.onSurfaceVariant)),
          _ => const LinearProgressIndicator(minHeight: 2),
        },
        if (enFile) ...[
          const SizedBox(height: 16),
          Row(children: [
            Expanded(
              child: FilledButton(key: const Key('detail-valider'), onPressed: onValider, child: const Text('Valider')),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: OutlinedButton(key: const Key('detail-refuser'), onPressed: onRefuser, child: const Text('Refuser')),
            ),
          ]),
        ],
        const SizedBox(height: 6),
        Align(
          alignment: Alignment.centerLeft,
          child: TextButton.icon(
            onPressed: () => context.go('/gestion/chauffeurs/${a.chauffeurId}'),
            icon: const Icon(Icons.open_in_new_rounded, size: 16),
            label: const Text('Ouvrir la fiche'),
          ),
        ),
      ]),
    );
  }
}

class _Verdict extends StatelessWidget {
  const _Verdict({required this.ok, required this.texte});

  final bool ok;
  final String texte;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final couleur = ok ? const Color(0xFF2E7D32) : scheme.error;
    return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Icon(ok ? Icons.check_circle_outline_rounded : Icons.block_rounded, size: 18, color: couleur),
      const SizedBox(width: 8),
      Expanded(child: Text(texte, style: TextStyle(color: couleur, fontWeight: FontWeight.w600))),
    ]);
  }
}
