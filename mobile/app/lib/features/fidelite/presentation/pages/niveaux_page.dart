import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/niveau.dart';
import '../providers/fidelite_providers.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

/// Grille des niveaux (section 5.2) : seuils de courses, plafond d'avance, délai, multiplicateur de points et
/// règle de travail Yango appliquée au classement mensuel.
class NiveauxPage extends ConsumerWidget {
  const NiveauxPage({super.key});

  static const _teintes = [Colors.brown, Colors.blueGrey, Colors.amber, Colors.cyan, Colors.deepPurple];

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    return Asynchrone(
      valeur: ref.watch(niveauxProvider),
      reessayer: () => ref.invalidate(niveauxProvider),
      donnees: (niveaux) => ContenuGestion(
        onRefresh: () => ref.refresh(niveauxProvider.future),
        children: [
          const NoteGestion('Le niveau est recalculé le 1er de chaque mois sur les courses du mois écoulé ; '
              'un retard de remboursement fait descendre d\'un niveau.'),
          espaceGestion,
          ListeGestion(
            titre: 'Grille des niveaux',
            vide: 'Aucun niveau',
            lignes: [
              for (final n in niveaux)
                LigneGestion(
                  key: Key('niveau-${n.code}'),
                  avatar: AvatarInitiales('', texte: '${n.ordre}',
                      couleur: _teintes[(n.ordre - 1).clamp(0, _teintes.length - 1)].shade100),
                  titre: n.libelle,
                  badge: PastilleStatutPremium(texte: 'Dès ${n.seuilCourses} courses/mois', couleur: Colors.amber),
                  sousTitre: 'Avance jusqu\'à ${fcfa(n.plafondCredit)} en ${n.delaiHeures} h'
                      '${n.nombreVersements > 1 ? ' (${n.nombreVersements} versements)' : ''} · '
                      'points ×${n.multiplicateurPoints} · règle Yango : ${n.workRuleId ?? 'inchangée'}',
                  trailing: admin
                      ? IconButton.filledTonal(
                          tooltip: 'Modifier',
                          icon: const Icon(Icons.edit_outlined),
                          onPressed: () async {
                            final modifie = await ouvrirPageFormulaire<bool>(context, (_) => _EditionNiveau(niveau: n));
                            if (modifie == true) ref.invalidate(niveauxProvider);
                          },
                        )
                      : null,
                ),
            ],
          ),
        ],
      ),
    );
  }
}

class _EditionNiveau extends ConsumerStatefulWidget {
  const _EditionNiveau({required this.niveau});

  final Niveau niveau;

  @override
  ConsumerState<_EditionNiveau> createState() => _EditionNiveauState();
}

class _EditionNiveauState extends ConsumerState<_EditionNiveau> {
  late final _seuil = TextEditingController(text: '${widget.niveau.seuilCourses}');
  late final _plafond = TextEditingController(text: '${widget.niveau.plafondCredit}');
  late final _delai = TextEditingController(text: '${widget.niveau.delaiHeures}');
  late final _multiplicateur = TextEditingController(text: '${widget.niveau.multiplicateurPoints}');
  late final _workRule = TextEditingController(text: widget.niveau.workRuleId ?? '');
  final _formulaire = GlobalKey<FormState>();
  bool _envoi = false;
  String? _erreurServeur;

  @override
  void dispose() {
    for (final c in [_seuil, _plafond, _delai, _multiplicateur, _workRule]) {
      c.dispose();
    }
    super.dispose();
  }

  int? _entier(TextEditingController c) => int.tryParse(c.text.trim());
  double? get _mult => double.tryParse(_multiplicateur.text.replaceAll(',', '.'));

  bool get _modifie {
    final n = widget.niveau;
    return _entier(_seuil) != n.seuilCourses ||
        _entier(_plafond) != n.plafondCredit ||
        _entier(_delai) != n.delaiHeures ||
        _mult != n.multiplicateurPoints ||
        _workRule.text.trim() != (n.workRuleId ?? '');
  }

  Future<void> _enregistrer() async {
    setState(() => _erreurServeur = null);
    if (!_formulaire.currentState!.validate()) return;
    final niveau = widget.niveau.copie(
      seuilCourses: _entier(_seuil),
      plafondCredit: _entier(_plafond),
      delaiHeures: _entier(_delai),
      multiplicateurPoints: _mult,
      workRuleId: _workRule.text.trim(),
    );
    setState(() => _envoi = true);
    try {
      await ref.read(fideliteRepositoryProvider).modifierNiveau(niveau).ouEchec();
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Niveau enregistré')));
      Navigator.pop(context, true);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreurServeur = f.message;
        });
      }
    }
  }

  Widget _champ(
    String libelle, {
    Key? cle,
    required TextEditingController controleur,
    required IconData icone,
    String? suffixe,
    String? aide,
    required String? Function(String?) validateur,
    List<TextInputFormatter>? filtres,
    TextInputType clavier = TextInputType.number,
  }) =>
      TextFormField(
        key: cle,
        controller: controleur,
        keyboardType: clavier,
        inputFormatters: filtres ?? [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(9)],
        decoration: decorationChampPremium(context, icone: icone, suffixeTexte: suffixe, aide: aide)
            .copyWith(labelText: libelle),
        validator: validateur,
      );

  @override
  Widget build(BuildContext context) {
    final n = widget.niveau;
    String? entier(String? v, {int min = 0, int max = 100000000}) {
      final x = int.tryParse((v ?? '').trim());
      if (x == null) return 'Nombre entier attendu';
      return x < min || x > max ? 'Entre $min et $max' : null;
    }

    return PageFormulaireGestion(
      occupe: _envoi,
      icone: Icons.military_tech_outlined,
      titre: 'Niveau ${n.libelle}',
      sousTitre: 'Rang ${n.ordre} de la grille · appliqué au classement du 1er du mois',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context, false), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-enregistrer-niveau'),
          libelle: 'Enregistrer',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _modifie ? _enregistrer : null,
        ),
      ],
      child: Form(
        key: _formulaire,
        onChanged: () => setState(() {}),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const EtapeDialogue(numero: 1, titre: 'Accès au niveau'),
          _champ('Courses par mois', cle: const Key('champ-seuil-niveau'), controleur: _seuil,
              icone: Icons.directions_car_outlined, suffixe: 'courses',
              aide: 'Courses terminées le mois écoulé pour atteindre ce niveau', validateur: (v) => entier(v, max: 100000)),
          const EtapeDialogue(numero: 2, titre: 'Avance'),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: _champ('Plafond', controleur: _plafond, icone: Icons.speed_rounded, suffixe: 'FCFA',
                  validateur: (v) => entier(v, max: 10000000)),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _champ('Délai de remboursement', controleur: _delai, icone: Icons.schedule_rounded,
                  suffixe: 'h', validateur: (v) => entier(v, min: 1, max: 720)),
            ),
          ]),
          const EtapeDialogue(numero: 3, titre: 'Fidélité et Yango'),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            SizedBox(
              width: 200,
              child: _champ('Points', controleur: _multiplicateur, icone: Icons.stars_rounded,
                  suffixe: '× par course',
                  clavier: const TextInputType.numberWithOptions(decimal: true),
                  filtres: [FilteringTextInputFormatter.allow(RegExp(r'[0-9.,]')), LengthLimitingTextInputFormatter(5)],
                  validateur: (v) {
                    final x = double.tryParse((v ?? '').replaceAll(',', '.'));
                    return x == null || x < 0 || x > 10 ? 'Entre 0 et 10' : null;
                  }),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _champ('Règle de travail Yango (id)', controleur: _workRule, icone: Icons.rule_rounded,
                  clavier: TextInputType.text,
                  aide: 'Vide = règle inchangée au changement de niveau',
                  filtres: [
                    FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9_-]')),
                    LengthLimitingTextInputFormatter(64),
                  ],
                  validateur: (_) => null),
            ),
          ]),
          const SizedBox(height: 14),
          if (!_modifie)
            Text('Aucune modification pour l\'instant.',
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(color: Theme.of(context).colorScheme.onSurfaceVariant)),
          if (_erreurServeur != null) ErreurDialogue(_erreurServeur!),
        ]),
      ),
    );
  }
}
