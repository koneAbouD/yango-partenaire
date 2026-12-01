import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/selecteur_date.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/promotion.dart';
import '../providers/fidelite_providers.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

/// Moteur de promotions (section 5.3) : l'administrateur crée et suspend des règles sans développement.
class PromotionsPage extends ConsumerWidget {
  const PromotionsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    final promotions = ref.watch(promotionsProvider);
    return Asynchrone(
      valeur: promotions,
      reessayer: () => ref.invalidate(promotionsProvider),
      donnees: (liste) {
        final actives = liste.where((p) => p.actif).length;
        final attribue = liste.fold<int>(0, (s, p) => s + p.budgetConsomme);
        return ContenuGestion(
          onRefresh: () => ref.refresh(promotionsProvider.future),
          children: [
            if (liste.isNotEmpty) ...[
              GrilleIndicateurs(children: [
                IndicateurGestion(icone: Icons.campaign_outlined, libelle: 'Promotions', valeur: '${liste.length}'),
                IndicateurGestion(icone: Icons.play_circle_outline_rounded, libelle: 'Actives', valeur: '$actives'),
                IndicateurGestion(icone: Icons.payments_outlined, libelle: 'Montant attribué', valeur: fcfa(attribue)),
              ]),
              espaceGestion,
            ],
            ListeGestion(
              titre: 'Règles de promotion',
              sousTitre: admin ? 'Activez ou suspendez une règle sans développement' : null,
              action: admin
                  ? FilledButton.icon(
                      key: const Key('bouton-nouvelle-promotion'),
                      onPressed: () async {
                        final creee = await ouvrirPageFormulaire<bool>(context, (_) => const _FormulairePromotion());
                        if (creee == true) ref.invalidate(promotionsProvider);
                      },
                      icon: const Icon(Icons.add),
                      label: const Text('Nouvelle promotion'),
                    )
                  : null,
              vide: 'Aucune promotion',
              lignes: [
                for (final p in liste)
                  LigneGestion(
                    key: Key('promotion-${p.code}'),
                    avatar: AvatarInitiales('', icone: Icons.local_offer_outlined,
                        couleur: p.actif ? null : Theme.of(context).colorScheme.surfaceContainerHigh),
                    titre: '${p.libelle} (${p.code})',
                    badge: PastilleStatutPremium(texte: libelleRecurrence(p.recurrence), couleur: Colors.blueGrey),
                    sousTitre: '${p.resume}\n${p.budgetMax == null ? 'Sans budget · ${fcfa(p.budgetConsomme)} attribués' : '${fcfa(p.budgetConsomme)} / ${fcfa(p.budgetMax!)}'}',
                    trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                      Text(p.actif ? 'Active' : 'Suspendue',
                          style: TextStyle(color: Theme.of(context).colorScheme.onSurfaceVariant)),
                      const SizedBox(width: 8),
                      Switch(
                        value: p.actif,
                        onChanged: !admin
                            ? null
                            : (actif) async {
                                final ok = await executer(context,
                                    () => ref.read(fideliteRepositoryProvider).activerPromotion(p.id, actif).ouEchec());
                                if (ok) ref.invalidate(promotionsProvider);
                              },
                      ),
                    ]),
                  ),
              ],
            ),
          ],
        );
      },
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

  bool _envoi = false;
  String? _erreurServeur;

  static const _recurrences = ['QUOTIDIENNE', 'HEBDOMADAIRE', 'MENSUELLE', 'PONCTUELLE'];
  static const _metriques = ['COURSES_TERMINEES', 'HEURES_CONNEXION', 'MONTANT_REMBOURSE', 'FILLEULS_ACTIFS'];
  static const _niveauxCodes = ['BRONZE', 'ARGENT', 'OR', 'PLATINE'];

  String get _uniteGain => switch (_typeGain) {
        'POURCENTAGE' => '%',
        'POINTS' => 'pts',
        _ => 'FCFA',
      };

  /// Phrase qui résume la règle, mise à jour à chaque saisie.
  String get _apercu {
    final libelle = _libelle.text.trim().isEmpty ? 'Promotion' : _libelle.text.trim();
    final cible = _niveaux.isEmpty ? 'tous les chauffeurs' : 'niveaux ${_niveaux.map(niveau).join(', ')}';
    final seuil = _seuil.text.trim().isEmpty ? '…' : _seuil.text.trim();
    final valeur = _valeur.text.trim().isEmpty ? '…' : _valeur.text.trim();
    final gain = switch (_typeGain) {
      'POURCENTAGE' => '$valeur % des remboursements',
      'POINTS' => '$valeur points',
      _ => '$valeur FCFA',
    };
    return '« $libelle » · ${libelleRecurrence(_recurrence).toLowerCase()}, $cible : '
        'au moins $seuil ${libelleMetrique(_metrique).toLowerCase()}, gain : $gain';
  }

  Future<void> _enregistrer() async {
    setState(() => _erreurServeur = null);
    if (!_formulaire.currentState!.validate()) return;
    if (_recurrence == 'PONCTUELLE' && _fin == null) return;
    final promotion = NouvellePromotion(
      code: _code.text.trim().toUpperCase(),
      libelle: Saisies.nettoyer(_libelle.text),
      recurrence: _recurrence,
      debut: _debut,
      fin: _fin,
      niveaux: _niveaux.toList(),
      metrique: _metrique,
      seuil: num.parse(_seuil.text.replaceAll(',', '.')),
      typeGain: _typeGain,
      valeur: num.parse(_valeur.text.replaceAll(',', '.')),
      budgetMax: montantSaisi(_budget),
      cumulable: _cumulable,
    );
    setState(() => _envoi = true);
    try {
      await ref.read(fideliteRepositoryProvider).creerPromotion(promotion).ouEchec();
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Promotion créée')));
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

  Widget _date(String libelle, DateTime? valeur, VoidCallback onTap, {VoidCallback? effacer}) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Material(
      color: scheme.surfaceContainerLow,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(rayonChampPremium),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5)),
      ),
      child: InkWell(
        borderRadius: BorderRadius.circular(rayonChampPremium),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(14, 10, 6, 10),
          child: Row(children: [
            Icon(Icons.event_rounded, color: scheme.onSurfaceVariant),
            const SizedBox(width: 10),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(libelle, style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
                Text(valeur == null ? 'Sans fin' : date(valeur),
                    style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w700)),
              ]),
            ),
            if (effacer != null)
              IconButton(
                  tooltip: 'Sans date de fin', icon: const Icon(Icons.close_rounded, size: 18), onPressed: effacer),
          ]),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    String? nombre(String? v) => num.tryParse((v ?? '').replaceAll(',', '.')) == null ? 'Nombre attendu' : null;
    final chiffres = [FilteringTextInputFormatter.allow(RegExp(r'[0-9.,]')), LengthLimitingTextInputFormatter(9)];
    return PageFormulaireGestion(
      occupe: _envoi,
      icone: Icons.campaign_outlined,
      titre: 'Nouvelle promotion',
      sousTitre: 'Une règle, une récompense, un budget',
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context, false), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-creer-promotion'),
          libelle: 'Créer la promotion',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _enregistrer,
        ),
      ],
      child: Form(
        key: _formulaire,
        onChanged: () => setState(() {}),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: scheme.primaryContainer.withValues(alpha: 0.4),
              borderRadius: BorderRadius.circular(14),
            ),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.visibility_outlined, size: 18, color: scheme.onPrimaryContainer),
              const SizedBox(width: 10),
              Expanded(
                child: Text(_apercu,
                    key: const Key('apercu-promotion'),
                    style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onPrimaryContainer, height: 1.4)),
              ),
            ]),
          ),
          const EtapeDialogue(numero: 1, titre: 'Identité'),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            SizedBox(
              width: 200,
              child: TextFormField(
                  key: const Key('champ-code'),
                  controller: _code,
                  textCapitalization: TextCapitalization.characters,
                  decoration: decorationChampPremium(context, hint: 'WEEKEND-60').copyWith(labelText: 'Code'),
                  inputFormatters: Saisies.code,
                  validator: (v) => (v ?? '').trim().length < 3 ? '3 caractères minimum' : null),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: TextFormField(
                  key: const Key('champ-libelle'),
                  controller: _libelle,
                  decoration: decorationChampPremium(context, hint: 'Bonus du week-end')
                      .copyWith(labelText: 'Libellé vu par les chauffeurs'),
                  inputFormatters: Saisies.libelle,
                  validator: Saisies.validerLibelle),
            ),
          ]),
          const EtapeDialogue(numero: 2, titre: 'Période'),
          ChoixPastilles<String>(
            options: [for (final r in _recurrences) (r, libelleRecurrence(r))],
            selection: _recurrence,
            onChanged: (r) => setState(() => _recurrence = r),
          ),
          const SizedBox(height: 12),
          Row(children: [
            Expanded(
              child: _date('Début', _debut, () async {
                final d = await choisirDate(context,
                    titre: 'Début', initiale: _debut, premiere: DateTime(2024), derniere: DateTime(2035));
                if (d != null) setState(() => _debut = d);
              }),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _date('Fin', _fin, () async {
                final d = await choisirDate(context,
                    titre: 'Fin', initiale: _fin ?? _debut, premiere: _debut, derniere: DateTime(2035));
                if (d != null) setState(() => _fin = d);
              }, effacer: _fin == null ? null : () => setState(() => _fin = null)),
            ),
          ]),
          if (_recurrence == 'PONCTUELLE' && _fin == null)
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: Text('Une promotion ponctuelle exige une date de fin.', style: TextStyle(color: scheme.error)),
            ),
          const EtapeDialogue(numero: 3, titre: 'Chauffeurs visés', detail: 'aucun niveau choisi = tous'),
          Wrap(spacing: 8, runSpacing: 8, children: [
            for (final n in _niveauxCodes)
              FilterChip(
                label: Text(niveau(n)),
                selected: _niveaux.contains(n),
                selectedColor: scheme.primaryContainer,
                backgroundColor: scheme.surfaceContainerLow,
                shape: const StadiumBorder(),
                onSelected: (s) => setState(() => s ? _niveaux.add(n) : _niveaux.remove(n)),
              ),
          ]),
          const EtapeDialogue(numero: 4, titre: 'Règle'),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: DropdownButtonFormField<String>(
                initialValue: _metrique,
                isExpanded: true,
                decoration: decorationChampPremium(context, icone: Icons.flag_outlined).copyWith(labelText: 'Condition'),
                items: [for (final m in _metriques) DropdownMenuItem(value: m, child: Text(libelleMetrique(m)))],
                onChanged: (v) => setState(() => _metrique = v!),
              ),
            ),
            const SizedBox(width: 12),
            SizedBox(
              width: 140,
              child: TextFormField(
                  key: const Key('champ-seuil'),
                  controller: _seuil,
                  keyboardType: TextInputType.number,
                  inputFormatters: chiffres,
                  decoration: decorationChampPremium(context, hint: '40').copyWith(labelText: 'Au moins'),
                  validator: nombre),
            ),
          ]),
          const SizedBox(height: 12),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: DropdownButtonFormField<String>(
                initialValue: _typeGain,
                isExpanded: true,
                decoration:
                    decorationChampPremium(context, icone: Icons.redeem_outlined).copyWith(labelText: 'Récompense'),
                items: const [
                  DropdownMenuItem(value: 'MONTANT', child: Text('Montant (FCFA)')),
                  DropdownMenuItem(value: 'POURCENTAGE', child: Text('% des remboursements')),
                  DropdownMenuItem(value: 'POINTS', child: Text('Points')),
                ],
                onChanged: (v) => setState(() => _typeGain = v!),
              ),
            ),
            const SizedBox(width: 12),
            SizedBox(
              width: 140,
              child: TextFormField(
                  key: const Key('champ-valeur'),
                  controller: _valeur,
                  keyboardType: TextInputType.number,
                  inputFormatters: chiffres,
                  decoration: decorationChampPremium(context, hint: '2000', suffixeTexte: _uniteGain)
                      .copyWith(labelText: 'Valeur'),
                  validator: nombre),
            ),
          ]),
          const EtapeDialogue(numero: 5, titre: 'Budget et cumul'),
          Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
            Expanded(
              child: TextFormField(
                  key: const Key('champ-budget'),
                  controller: _budget,
                  keyboardType: TextInputType.number,
                  inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(10)],
                  decoration: decorationChampPremium(context,
                          icone: Icons.account_balance_wallet_outlined, suffixeTexte: 'FCFA', aide: 'Vide = sans plafond')
                      .copyWith(labelText: 'Budget maximal')),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: const Text('Cumulable', style: TextStyle(fontWeight: FontWeight.w700)),
                subtitle: const Text('avec d\'autres promotions'),
                value: _cumulable,
                onChanged: (v) => setState(() => _cumulable = v),
              ),
            ),
          ]),
          if (_erreurServeur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreurServeur!)],
        ]),
      ),
    );
  }
}
