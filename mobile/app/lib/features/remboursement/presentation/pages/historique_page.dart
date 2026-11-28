import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../avance/presentation/widgets/pastille_statut.dart';
import '../../domain/entities/changement_vehicule.dart';
import '../providers/remboursement_providers.dart';

/// Historique du chauffeur : avances, remboursements et retenues, changements de véhicule. Onglets en sélecteur à
/// pastille, une carte par opération.
class HistoriquePage extends ConsumerWidget {
  const HistoriquePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final historique = ref.watch(monHistoriqueProvider);
    return DefaultTabController(
      length: 3,
      child: Scaffold(
        appBar: const AppHeader(title: 'Historique', bottom: _Onglets()),
        body: RefreshIndicator(
          onRefresh: () => ref.refresh(monHistoriqueProvider.future),
          child: Asynchrone(
            valeur: historique,
            reessayer: () => ref.invalidate(monHistoriqueProvider),
            donnees: (h) => TabBarView(children: [
              _Liste(
                vide: const EtatVide(icone: Icons.bolt_outlined, texte: 'Aucune avance pour le moment'),
                elements: [
                  for (final a in h.avances)
                    CartePremium(
                      padding: EdgeInsets.zero,
                      onTap: () => context.push('/chauffeur/avances/${a.id}'),
                      child: LignePremium(
                        icone: Icons.bolt_rounded,
                        titre: fcfa(a.montant),
                        sousTitre: 'Demandée le ${date(a.demandeeLe)}'
                            '${a.statut.ouverte ? ' · reste ${fcfa(a.resteDu)}' : ''}',
                        trailing: PastilleStatut(a.statut),
                      ),
                    ),
                ],
              ),
              _Liste(
                vide: const EtatVide(icone: Icons.payments_outlined, texte: 'Aucun remboursement pour le moment'),
                elements: [
                  for (final r in h.remboursements)
                    CartePremium(
                      padding: EdgeInsets.zero,
                      child: LignePremium(
                        icone: r.canal == 'RETENUE_YANGO' ? Icons.autorenew_rounded : Icons.payments_outlined,
                        titre: fcfa(r.montant),
                        sousTitre: '${r.libelleCanal} · ${dateHeure(r.date)}',
                      ),
                    ),
                ],
              ),
              _Liste(
                vide: const EtatVide(
                  icone: Icons.directions_car_outlined,
                  texte: 'Aucun changement de véhicule pour le moment',
                ),
                elements: [
                  for (final c in h.changementsVehicule)
                    CartePremium(padding: EdgeInsets.zero, child: _LigneChangementVehicule(changement: c)),
                ],
              ),
            ]),
          ),
        ),
      ),
    );
  }
}

/// Sélecteur à deux onglets : fond crème, onglet actif en pastille blanche.
class _Onglets extends StatelessWidget implements PreferredSizeWidget {
  const _Onglets();

  @override
  Size get preferredSize => const Size.fromHeight(56);

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
      child: Container(
        height: 46,
        padding: const EdgeInsets.all(4),
        decoration: BoxDecoration(color: scheme.surfaceContainerHigh, borderRadius: BorderRadius.circular(14)),
        child: TabBar(
          indicatorSize: TabBarIndicatorSize.tab,
          dividerColor: Colors.transparent,
          indicator: BoxDecoration(
            color: scheme.surfaceContainerLowest,
            borderRadius: BorderRadius.circular(10),
            boxShadow: [
              BoxShadow(color: scheme.shadow.withValues(alpha: 0.06), blurRadius: 6, offset: const Offset(0, 2)),
            ],
          ),
          labelColor: scheme.onSurface,
          unselectedLabelColor: scheme.onSurfaceVariant,
          labelPadding: const EdgeInsets.symmetric(horizontal: 4),
          labelStyle: theme.textTheme.titleSmall?.copyWith(fontSize: 13, fontWeight: FontWeight.w700),
          unselectedLabelStyle: theme.textTheme.titleSmall?.copyWith(fontSize: 13, fontWeight: FontWeight.w500),
          splashBorderRadius: BorderRadius.circular(10),
          // Trois onglets sur un écran de téléphone : un libellé trop long se réduit plutôt que d'être coupé.
          tabs: [
            for (final libelle in ['Avances', 'Remboursements', 'Véhicules'])
              Tab(child: FittedBox(fit: BoxFit.scaleDown, child: Text(libelle))),
          ],
        ),
      ),
    );
  }
}

/// Un changement de véhicule : « ancienne plaque → nouvelle plaque », modèles et date, et son origine.
class _LigneChangementVehicule extends StatelessWidget {
  const _LigneChangementVehicule({required this.changement});

  final ChangementVehicule changement;

  @override
  Widget build(BuildContext context) {
    final c = changement;
    final ancien = c.ancienneImmatriculation ?? c.ancienLibelle;
    final nouveau = c.nouvelleImmatriculation ?? c.nouveauLibelle;
    final titre = switch ((ancien, nouveau)) {
      (null, final n?) => 'Véhicule ajouté : $n',
      (final a?, null) => 'Véhicule retiré : $a',
      (final a?, final n?) => '$a → $n',
      _ => 'Changement de véhicule',
    };
    final modeles = [c.ancienLibelle, c.nouveauLibelle].whereType<String>().join(' → ');
    return LignePremium(
      icone: c.retrait ? Icons.no_crash_outlined : Icons.swap_horiz_rounded,
      titre: titre,
      sousTitre: [if (modeles.isNotEmpty) modeles, dateHeure(c.date)].join(' · '),
      trailing: c.depuisApplication
          ? const PastilleStatutPremium(texte: 'Par vous', couleur: Colors.amber)
          : const PastilleStatutPremium(texte: 'Par Yango', couleur: Colors.blueGrey),
    );
  }
}

class _Liste extends StatelessWidget {
  const _Liste({required this.elements, required this.vide});

  final List<Widget> elements;
  final Widget vide;

  @override
  Widget build(BuildContext context) => elements.isEmpty
      ? ListView(padding: const EdgeInsets.all(16), children: [vide])
      : ListView.separated(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          itemCount: elements.length,
          separatorBuilder: (_, _) => const SizedBox(height: 10),
          itemBuilder: (_, i) => elements[i],
        );
}
