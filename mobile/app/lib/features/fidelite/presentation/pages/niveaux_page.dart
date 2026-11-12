import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/niveau.dart';
import '../providers/fidelite_providers.dart';

/// Grille des niveaux (section 5.2) : seuils de courses, plafond d'avance, délai, multiplicateur de points et
/// règle de travail Yango appliquée au classement mensuel.
class NiveauxPage extends ConsumerWidget {
  const NiveauxPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    return Asynchrone(
      valeur: ref.watch(niveauxProvider),
      reessayer: () => ref.invalidate(niveauxProvider),
      donnees: (niveaux) => ListView(padding: const EdgeInsets.all(16), children: [
        for (final n in niveaux)
          Card(
            child: ListTile(
              key: Key('niveau-${n.code}'),
              leading: CircleAvatar(child: Text('${n.ordre}')),
              title: Text(n.libelle),
              subtitle: Text('Dès ${n.seuilCourses} courses/mois · avance jusqu\'à ${fcfa(n.plafondCredit)} '
                  'en ${n.delaiHeures} h${n.nombreVersements > 1 ? ' (${n.nombreVersements} versements)' : ''}\n'
                  'Points ×${n.multiplicateurPoints} · règle Yango : ${n.workRuleId ?? 'inchangée'}'),
              isThreeLine: true,
              trailing: admin
                  ? IconButton(
                      tooltip: 'Modifier',
                      icon: const Icon(Icons.edit_outlined),
                      onPressed: () async {
                        final modifie = await showDialog<bool>(
                            context: context, builder: (_) => _EditionNiveau(niveau: n));
                        if (modifie == true) ref.invalidate(niveauxProvider);
                      },
                    )
                  : null,
            ),
          ),
        const Padding(
          padding: EdgeInsets.all(8),
          child: Text('Le niveau est recalculé le 1er de chaque mois sur les courses du mois écoulé ; '
              'un retard de remboursement fait descendre d\'un niveau.'),
        ),
      ]),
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

  @override
  void dispose() {
    for (final c in [_seuil, _plafond, _delai, _multiplicateur, _workRule]) {
      c.dispose();
    }
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final chiffres = [FilteringTextInputFormatter.digitsOnly];
    return AlertDialog(
      title: Text('Niveau ${widget.niveau.libelle}'),
      content: Column(mainAxisSize: MainAxisSize.min, children: [
        TextField(
            key: const Key('champ-seuil-niveau'),
            controller: _seuil,
            inputFormatters: chiffres,
            decoration: const InputDecoration(labelText: 'Courses par mois')),
        TextField(
            controller: _plafond, inputFormatters: chiffres, decoration: const InputDecoration(labelText: 'Plafond (FCFA)')),
        TextField(
            controller: _delai, inputFormatters: chiffres, decoration: const InputDecoration(labelText: 'Délai (heures)')),
        TextField(controller: _multiplicateur, decoration: const InputDecoration(labelText: 'Multiplicateur de points')),
        TextField(controller: _workRule, decoration: const InputDecoration(labelText: 'Règle de travail Yango (id)')),
      ]),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
        FilledButton(
          key: const Key('bouton-enregistrer-niveau'),
          onPressed: () async {
            final navigateur = Navigator.of(context);
            final niveau = widget.niveau.copie(
              seuilCourses: int.tryParse(_seuil.text),
              plafondCredit: int.tryParse(_plafond.text),
              delaiHeures: int.tryParse(_delai.text),
              multiplicateurPoints: double.tryParse(_multiplicateur.text.replaceAll(',', '.')),
              workRuleId: _workRule.text.trim(),
            );
            final ok = await executer(context, () => ref.read(fideliteRepositoryProvider).modifierNiveau(niveau).ouEchec(),
                succes: 'Niveau enregistré');
            if (ok) navigateur.pop(true);
          },
          child: const Text('Enregistrer'),
        ),
      ],
    );
  }
}
