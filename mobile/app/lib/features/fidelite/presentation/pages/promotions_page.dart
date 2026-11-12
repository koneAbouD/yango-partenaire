import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/promotion.dart';
import '../providers/fidelite_providers.dart';

/// Moteur de promotions (section 5.3) : l'administrateur crée et suspend des règles sans développement.
class PromotionsPage extends ConsumerWidget {
  const PromotionsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    final promotions = ref.watch(promotionsProvider);
    return Scaffold(
      floatingActionButton: admin
          ? FloatingActionButton.extended(
              key: const Key('bouton-nouvelle-promotion'),
              onPressed: () async {
                final creee = await showDialog<bool>(context: context, builder: (_) => const _FormulairePromotion());
                if (creee == true) ref.invalidate(promotionsProvider);
              },
              icon: const Icon(Icons.add),
              label: const Text('Nouvelle promotion'),
            )
          : null,
      body: Asynchrone(
        valeur: promotions,
        reessayer: () => ref.invalidate(promotionsProvider),
        donnees: (liste) => liste.isEmpty
            ? const Center(child: Text('Aucune promotion'))
            : ListView.separated(
                padding: const EdgeInsets.only(bottom: 88),
                itemCount: liste.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (_, i) {
                  final p = liste[i];
                  final budget = p.budgetMax == null
                      ? 'Sans budget · ${fcfa(p.budgetConsomme)} attribués'
                      : '${fcfa(p.budgetConsomme)} / ${fcfa(p.budgetMax!)}';
                  return ListTile(
                    key: Key('promotion-${p.code}'),
                    title: Text('${p.libelle} (${p.code})'),
                    subtitle: Text('${libelleRecurrence(p.recurrence)} · ${p.resume}\n$budget'),
                    isThreeLine: true,
                    trailing: Switch(
                      value: p.actif,
                      onChanged: !admin
                          ? null
                          : (actif) async {
                              final ok = await executer(context,
                                  () => ref.read(fideliteRepositoryProvider).activerPromotion(p.id, actif).ouEchec());
                              if (ok) ref.invalidate(promotionsProvider);
                            },
                    ),
                  );
                },
              ),
      ),
    );
  }
}

class _FormulairePromotion extends ConsumerStatefulWidget {
  const _FormulairePromotion();

  @override
  ConsumerState<_FormulairePromotion> createState() => _FormulairePromotionState();
}

class _FormulairePromotionState extends ConsumerState<_FormulairePromotion> {
  final _formulaire = GlobalKey<FormState>();
  final _code = TextEditingController();
  final _libelle = TextEditingController();
  final _seuil = TextEditingController();
  final _valeur = TextEditingController();
  final _budget = TextEditingController();
  String _recurrence = 'HEBDOMADAIRE';
  String _metrique = 'COURSES_TERMINEES';
  String _typeGain = 'MONTANT';
  final Set<String> _niveaux = {};
  bool _cumulable = true;
  DateTime _debut = DateTime.now();
  DateTime? _fin;

  @override
  void dispose() {
    for (final c in [_code, _libelle, _seuil, _valeur, _budget]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _enregistrer() async {
    if (!_formulaire.currentState!.validate()) return;
    final promotion = NouvellePromotion(
      code: _code.text.trim().toUpperCase(),
      libelle: _libelle.text.trim(),
      recurrence: _recurrence,
      debut: _debut,
      fin: _fin,
      niveaux: _niveaux.toList(),
      metrique: _metrique,
      seuil: num.parse(_seuil.text.replaceAll(',', '.')),
      typeGain: _typeGain,
      valeur: num.parse(_valeur.text.replaceAll(',', '.')),
      budgetMax: _budget.text.trim().isEmpty ? null : int.parse(_budget.text.trim()),
      cumulable: _cumulable,
    );
    final navigateur = Navigator.of(context);
    final ok = await executer(context, () => ref.read(fideliteRepositoryProvider).creerPromotion(promotion).ouEchec(),
        succes: 'Promotion créée');
    if (ok) navigateur.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    String? obligatoire(String? v) => v == null || v.trim().isEmpty ? 'Obligatoire' : null;
    String? nombre(String? v) => num.tryParse((v ?? '').replaceAll(',', '.')) == null ? 'Nombre attendu' : null;
    return AlertDialog(
      title: const Text('Nouvelle promotion'),
      content: SizedBox(
        width: 520,
        child: Form(
          key: _formulaire,
          child: ListView(shrinkWrap: true, children: [
            TextFormField(
                key: const Key('champ-code'),
                controller: _code,
                decoration: const InputDecoration(labelText: 'Code (ex. WEEKEND-60)'),
                inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9_-]'))],
                validator: (v) => (v ?? '').trim().length < 3 ? '3 caractères minimum' : null),
            TextFormField(
                key: const Key('champ-libelle'),
                controller: _libelle,
                decoration: const InputDecoration(labelText: 'Libellé affiché aux chauffeurs'),
                validator: obligatoire),
            const SizedBox(height: 8),
            DropdownButtonFormField<String>(
              initialValue: _recurrence,
              decoration: const InputDecoration(labelText: 'Période'),
              items: [
                for (final r in ['QUOTIDIENNE', 'HEBDOMADAIRE', 'MENSUELLE', 'PONCTUELLE'])
                  DropdownMenuItem(value: r, child: Text(libelleRecurrence(r))),
              ],
              onChanged: (v) => setState(() => _recurrence = v!),
            ),
            Row(children: [
              Expanded(
                child: TextButton(
                  onPressed: () async {
                    final d = await showDatePicker(
                        context: context, initialDate: _debut, firstDate: DateTime(2024), lastDate: DateTime(2035));
                    if (d != null) setState(() => _debut = d);
                  },
                  child: Text('Début : ${date(_debut)}'),
                ),
              ),
              Expanded(
                child: TextButton(
                  onPressed: () async {
                    final d = await showDatePicker(
                        context: context, initialDate: _fin ?? _debut, firstDate: _debut, lastDate: DateTime(2035));
                    setState(() => _fin = d);
                  },
                  child: Text(_fin == null ? 'Sans fin' : 'Fin : ${date(_fin!)}'),
                ),
              ),
            ]),
            if (_recurrence == 'PONCTUELLE' && _fin == null)
              Text('Une promotion ponctuelle exige une date de fin.',
                  style: TextStyle(color: Theme.of(context).colorScheme.error)),
            const SizedBox(height: 8),
            Text('Cible (aucun niveau coché = tous les chauffeurs)', style: Theme.of(context).textTheme.labelLarge),
            Wrap(spacing: 8, children: [
              for (final n in ['BRONZE', 'ARGENT', 'OR', 'PLATINE'])
                FilterChip(
                  label: Text(niveau(n)),
                  selected: _niveaux.contains(n),
                  onSelected: (s) => setState(() => s ? _niveaux.add(n) : _niveaux.remove(n)),
                ),
            ]),
            const SizedBox(height: 8),
            Row(children: [
              Expanded(
                child: DropdownButtonFormField<String>(
                  initialValue: _metrique,
                  decoration: const InputDecoration(labelText: 'Condition'),
                  items: [
                    for (final m in ['COURSES_TERMINEES', 'HEURES_CONNEXION', 'MONTANT_REMBOURSE', 'FILLEULS_ACTIFS'])
                      DropdownMenuItem(value: m, child: Text(libelleMetrique(m))),
                  ],
                  onChanged: (v) => setState(() => _metrique = v!),
                ),
              ),
              const SizedBox(width: 8),
              SizedBox(
                width: 120,
                child: TextFormField(
                    key: const Key('champ-seuil'),
                    controller: _seuil,
                    keyboardType: TextInputType.number,
                    decoration: const InputDecoration(labelText: 'Au moins'),
                    validator: nombre),
              ),
            ]),
            Row(children: [
              Expanded(
                child: DropdownButtonFormField<String>(
                  initialValue: _typeGain,
                  decoration: const InputDecoration(labelText: 'Récompense'),
                  items: const [
                    DropdownMenuItem(value: 'MONTANT', child: Text('Montant (FCFA)')),
                    DropdownMenuItem(value: 'POURCENTAGE', child: Text('% des remboursements')),
                    DropdownMenuItem(value: 'POINTS', child: Text('Points')),
                  ],
                  onChanged: (v) => setState(() => _typeGain = v!),
                ),
              ),
              const SizedBox(width: 8),
              SizedBox(
                width: 120,
                child: TextFormField(
                    key: const Key('champ-valeur'),
                    controller: _valeur,
                    keyboardType: TextInputType.number,
                    decoration: const InputDecoration(labelText: 'Valeur'),
                    validator: nombre),
              ),
            ]),
            TextFormField(
                key: const Key('champ-budget'),
                controller: _budget,
                keyboardType: TextInputType.number,
                inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                decoration: const InputDecoration(labelText: 'Budget maximal (FCFA, facultatif)')),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: const Text('Cumulable avec d\'autres promotions'),
              value: _cumulable,
              onChanged: (v) => setState(() => _cumulable = v),
            ),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
        FilledButton(key: const Key('bouton-creer-promotion'), onPressed: _enregistrer, child: const Text('Créer')),
      ],
    );
  }
}
