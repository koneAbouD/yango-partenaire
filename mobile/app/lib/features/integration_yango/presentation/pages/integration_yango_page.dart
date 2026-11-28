import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../providers/integration_yango_providers.dart';

/// État des synchronisations Yango et opérations à vérifier (section 10, « intégration Yango »).
class IntegrationYangoPage extends ConsumerWidget {
  const IntegrationYangoPage({super.key});

  static const _libelles = {
    'CHAUFFEURS': 'Chauffeurs',
    'VEHICULES': 'Véhicules du parc',
    'REGLES_TRAVAIL': 'Règles de travail',
    'CATEGORIES': 'Catégories de transactions',
    'COMMANDES': 'Commandes',
    'TRANSACTIONS': 'Transactions',
  };

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final etat = ref.watch(etatIntegrationProvider);
    final repository = ref.read(integrationYangoRepositoryProvider);
    final scheme = Theme.of(context).colorScheme;
    return Asynchrone(
      valeur: etat,
      reessayer: () => ref.invalidate(etatIntegrationProvider),
      donnees: (e) {
        final enErreur = e.flux.where((f) => f.enErreur).length;
        return ContenuGestion(
          onRefresh: () => ref.refresh(etatIntegrationProvider.future),
          children: [
            GrilleIndicateurs(children: [
              IndicateurGestion(icone: Icons.sync_rounded, libelle: 'Flux synchronisés', valeur: '${e.flux.length}'),
              IndicateurGestion(icone: Icons.sync_problem_rounded, libelle: 'Flux en erreur', valeur: '$enErreur',
                  alerte: enErreur > 0),
              IndicateurGestion(icone: Icons.fact_check_outlined, libelle: 'Opérations à vérifier',
                  valeur: '${e.operations.length}', alerte: e.operations.isNotEmpty),
            ]),
            espaceGestion,
            ListeGestion(
              titre: 'Synchronisations',
              sousTitre: 'Lancées au démarrage du backend puis selon leur planning',
              vide: 'Aucune synchronisation',
              lignes: [
                for (final f in e.flux)
                  LigneGestion(
                    avatar: AvatarInitiales('',
                        icone: f.enErreur ? Icons.error_outline_rounded : Icons.check_rounded,
                        couleur: f.enErreur ? scheme.errorContainer : Colors.green.shade100),
                    titre: _libelles[f.flux] ?? f.flux,
                    badge: f.enErreur ? const PastilleStatutPremium(texte: 'En erreur', couleur: Colors.red) : null,
                    sousTitre: [
                      'Dernier succès : ${f.dernierSucces == null ? 'jamais' : dateHeure(f.dernierSucces!)}',
                      if (f.derniereErreur != null) 'Dernière erreur : ${f.derniereErreur}',
                    ].join('\n'),
                    trailing: OutlinedButton.icon(
                      icon: const Icon(Icons.refresh_rounded, size: 18),
                      onPressed: () => executer(context, () => repository.forcerSynchronisation(f.flux).ouEchec(),
                          succes: 'Synchronisation lancée'),
                      label: const Text('Synchroniser'),
                    ),
                  ),
              ],
            ),
            espaceGestion,
            ListeGestion(
              titre: 'Opérations à vérifier',
              vide: 'Aucune',
              lignes: [
                for (final o in e.operations)
                  LigneGestion(
                    avatar: AvatarInitiales('', icone: Icons.receipt_long_outlined, couleur: Colors.orange.shade100),
                    titre: '${o.type}${o.montant == null ? '' : ' · ${fcfa(o.montant!)}'}',
                    badge: PastilleStatutPremium(texte: o.statut, couleur: Colors.orange),
                    sousTitre: '${dateHeure(o.creeLe)}${o.derniereErreur == null ? '' : '\n${o.derniereErreur}'}',
                    trailing: o.relancable
                        ? FilledButton.tonalIcon(
                            icon: const Icon(Icons.replay_rounded, size: 18),
                            onPressed: () async {
                              if (await executer(context, () => repository.relancer(o.id).ouEchec(),
                                  succes: 'Opération relancée')) {
                                ref.invalidate(etatIntegrationProvider);
                              }
                            },
                            label: const Text('Relancer'),
                          )
                        : null,
                  ),
              ],
            ),
          ],
        );
      },
    );
  }
}
