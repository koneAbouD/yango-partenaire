import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../avance/domain/entities/statut_avance.dart';
import '../../../avance/presentation/providers/avance_providers.dart';
import '../../../avance/presentation/widgets/pastille_statut.dart';
import '../../../remboursement/presentation/providers/remboursement_providers.dart';
import '../../../remboursement/presentation/widgets/encaissement_especes_dialog.dart';
import '../providers/recouvrement_providers.dart';

/// Dettes en retard : la plus ancienne d'abord ; encaissement en espèces et contentieux (administrateur).
class RecouvrementPage extends ConsumerWidget {
  const RecouvrementPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final dettes = ref.watch(dettesEnRetardProvider);
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    final scheme = Theme.of(context).colorScheme;
    return Asynchrone(
      valeur: dettes,
      reessayer: () => ref.invalidate(dettesEnRetardProvider),
      donnees: (liste) {
        final total = liste.fold<int>(0, (s, d) => s + d.restant);
        final graves = liste.where((d) => d.joursRetard > 15).length;
        final contentieux = liste.where((d) => d.statut == StatutAvance.contentieux).length;
        return ContenuGestion(
          onRefresh: () => ref.refresh(dettesEnRetardProvider.future),
          children: [
            if (liste.isNotEmpty) ...[
              GrilleIndicateurs(children: [
                IndicateurGestion(icone: Icons.people_alt_outlined, libelle: 'Chauffeurs en retard', valeur: '${liste.length}'),
                IndicateurGestion(icone: Icons.account_balance_wallet_outlined, libelle: 'Reste à recouvrer',
                    valeur: fcfa(total), alerte: true),
                IndicateurGestion(icone: Icons.timer_off_outlined, libelle: 'Plus de 15 jours', valeur: '$graves',
                    alerte: graves > 0),
                IndicateurGestion(icone: Icons.gavel_rounded, libelle: 'En contentieux', valeur: '$contentieux'),
              ]),
              espaceGestion,
            ],
            ListeGestion(
              titre: 'Dettes en retard',
              sousTitre: liste.isEmpty ? null : 'Touchez une ligne pour ouvrir la fiche du chauffeur',
              vide: 'Aucune dette en retard',
              lignes: [
                for (final d in liste)
                  LigneGestion(
                    avatar: AvatarInitiales(d.nom,
                        texte: '${d.joursRetard}j',
                        couleur: d.joursRetard > 15 ? scheme.errorContainer : Colors.orange.shade100),
                    titre: '${d.nom} · ${fcfa(d.restant)}',
                    badge: PastilleStatut(d.statut),
                    sousTitre: '${d.telephone ?? ''} · échéance du ${date(d.plusAncienneEcheance)}'
                        '${d.contentieuxPropose && d.statut != StatutAvance.contentieux ? ' · contentieux proposé' : ''}',
                    onTap: () => context.go('/gestion/chauffeurs/${d.chauffeurId}'),
                    trailing: Wrap(spacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
                      if (admin && d.statut != StatutAvance.contentieux)
                        IconButton(
                          tooltip: 'Passer en contentieux',
                          icon: const Icon(Icons.gavel),
                          onPressed: () async {
                            final motif = await demanderTexte(context, titre: 'Contentieux', libelle: 'Motif');
                            if (motif == null || !context.mounted) return;
                            if (await executer(context,
                                () => ref.read(avanceRepositoryProvider).passerEnContentieux(d.avanceId, motif).ouEchec(),
                                succes: 'Dette passée en contentieux')) {
                              ref.invalidate(dettesEnRetardProvider);
                            }
                          },
                        ),
                      FilledButton.tonalIcon(
                        icon: const Icon(Icons.payments_outlined, size: 18),
                        onPressed: () async {
                          if (await encaisserEspeces(
                              context, ref.read(remboursementRepositoryProvider), d.chauffeurId, d.restant,
                              nom: d.nom)) {
                            ref.invalidate(dettesEnRetardProvider);
                          }
                        },
                        label: const Text('Encaisser'),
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
