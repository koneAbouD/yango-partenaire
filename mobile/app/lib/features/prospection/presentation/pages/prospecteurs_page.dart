import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../providers/prospection_providers.dart';
import '../widgets/ajout_prospecteur_dialog.dart';

/// Fiches des prospecteurs. Le compte de connexion est créé dans Keycloak avec le même téléphone.
class ProspecteursPage extends ConsumerWidget {
  const ProspecteursPage({super.key});

  Future<void> _creer(BuildContext context, WidgetRef ref) async {
    if (await ajouterProspecteur(context, ref.read(prospectionRepositoryProvider)) != null) {
      ref.invalidate(prospecteursProvider);
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final prospecteurs = ref.watch(prospecteursProvider);
    return Asynchrone(
      valeur: prospecteurs,
      reessayer: () => ref.invalidate(prospecteursProvider),
      donnees: (liste) {
        final actifs = liste.where((p) => p.statut == 'ACTIF').length;
        final salaries = liste.where((p) => p.type == 'SALARIE').length;
        return ContenuGestion(
          onRefresh: () => ref.refresh(prospecteursProvider.future),
          children: [
            GrilleIndicateurs(children: [
              IndicateurGestion(icone: Icons.badge_outlined, libelle: 'Prospecteurs', valeur: '${liste.length}'),
              IndicateurGestion(icone: Icons.check_circle_outline_rounded, libelle: 'Actifs', valeur: '$actifs'),
              IndicateurGestion(icone: Icons.work_outline_rounded, libelle: 'Salariés', valeur: '$salaries',
                  detail: '${liste.length - salaries} indépendant(s)'),
            ]),
            espaceGestion,
            ListeGestion(
              titre: 'Équipe terrain',
              sousTitre: 'Chaque prospecteur se connecte à l\'application avec son numéro',
              action: FilledButton.icon(
                key: const Key('bouton-nouveau-prospecteur'),
                onPressed: () => _creer(context, ref),
                icon: const Icon(Icons.person_add_alt_1_rounded),
                label: const Text('Prospecteur'),
              ),
              vide: 'Aucun prospecteur',
              lignes: [
                for (final p in liste)
                  LigneGestion(
                    avatar: AvatarInitiales(p.nom),
                    titre: p.nom,
                    badge: PastilleStatutPremium(
                      texte: p.statut == 'ACTIF' ? 'Actif' : (p.statut == 'SUSPENDU' ? 'Suspendu' : p.statut),
                      couleur: p.statut == 'ACTIF' ? Colors.green : Colors.grey,
                    ),
                    sousTitre: '${p.telephone} · ${p.type == 'SALARIE' ? 'Salarié' : 'Indépendant'}'
                        '${p.creationDirecte ? ' · crée sans validation' : ' · ses créations sont validées'}',
                    trailing: Tooltip(
                      message: 'Création sans validation : ses chauffeurs sont validés d\'office (sauf signal '
                          'anti-fraude), ses nouveaux véhicules ajoutés sans demande.',
                      child: Row(mainAxisSize: MainAxisSize.min, children: [
                        Text('Sans validation', style: Theme.of(context).textTheme.labelMedium),
                        const SizedBox(width: 6),
                        Switch(
                          key: Key('creation-directe-${p.id}'),
                          value: p.creationDirecte,
                          onChanged: (actif) async {
                            if (await executer(
                                context,
                                () => ref.read(prospectionRepositoryProvider).modifierCreationDirecte(p.id, actif).ouEchec(),
                                succes: actif
                                    ? '${p.nom} crée désormais sans validation'
                                    : 'Les créations de ${p.nom} seront validées')) {
                              ref.invalidate(prospecteursProvider);
                            }
                          },
                        ),
                      ]),
                    ),
                  ),
              ],
            ),
          ],
        );
      },
    );
  }
}
