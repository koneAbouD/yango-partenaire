import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../providers/chauffeur_providers.dart';
import '../widgets/modification_vehicule_dialog.dart';
import '../widgets/statut_vehicule.dart';

/// Fiche d'un véhicule du parc, à l'image de la fiche chauffeur (ADR 0031) : identité et statut Yango, actions,
/// caractéristiques, chauffeurs liés (lien vers leur fiche) et historique des affectations.
class FicheVehiculePage extends ConsumerWidget {
  const FicheVehiculePage({super.key, required this.yangoCarId});

  final String yangoCarId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final fiche = ref.watch(ficheVehiculeProvider(yangoCarId));
    final session = ref.watch(sessionProvider).valueOrNull;
    final peutModifier = (session?.estAdmin ?? false) || (session?.roles.contains('GESTIONNAIRE') ?? false);
    void rafraichir() => ref.invalidate(ficheVehiculeProvider(yangoCarId));
    return Asynchrone(
      valeur: fiche,
      reessayer: rafraichir,
      donnees: (v) {
        final theme = Theme.of(context);
        final scheme = theme.colorScheme;
        final chauffeurs = ListeGestion(
          titre: 'Chauffeurs liés',
          sousTitre: v.chauffeurs.length > 1 ? 'Véhicule partagé par ${v.chauffeurs.length} chauffeurs' : null,
          vide: 'Aucun chauffeur lié à ce véhicule',
          lignes: [
            for (final c in v.chauffeurs)
              LigneGestion(
                key: Key('chauffeur-lie-${c.id}'),
                avatar: AvatarInitiales(c.nom),
                titre: c.nom.isEmpty ? 'Chauffeur' : c.nom,
                sousTitre: [
                  if (c.telephone != null && c.telephone!.isNotEmpty) c.telephone!,
                  if (c.statut != null && c.statut != 'ACTIF') c.statut!.toLowerCase(),
                ].join(' · '),
                onTap: () => context.go('/gestion/chauffeurs/${c.id}'),
              ),
          ],
        );
        final historique = ListeGestion(
          titre: 'Historique des affectations',
          sousTitre: v.historique.isEmpty ? null : '${v.historique.length} événement${v.historique.length > 1 ? 's' : ''}',
          vide: 'Aucune affectation enregistrée',
          lignes: [
            for (final a in v.historique)
              LigneGestion(
                avatar: AvatarInitiales('',
                    icone: a.pris ? Icons.login_rounded : Icons.logout_rounded,
                    couleur: a.pris ? Colors.green.shade100 : scheme.surfaceContainerHigh),
                titre: '${a.chauffeur.isEmpty ? 'Un chauffeur' : a.chauffeur} ${a.pris ? 'a pris' : 'a quitté'} le véhicule',
                sousTitre: [dateHeure(a.date), if (a.libelleOrigine.isNotEmpty) a.libelleOrigine].join(' · '),
                onTap: () => context.go('/gestion/chauffeurs/${a.chauffeurId}'),
              ),
          ],
        );
        return ContenuGestion(
          onRefresh: () => ref.refresh(ficheVehiculeProvider(yangoCarId).future),
          children: [
            CarteVedette(
              child: Row(children: [
                Container(
                  width: 56,
                  height: 56,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
                  child: Icon(Icons.directions_car_rounded, size: 28, color: scheme.onPrimaryContainer),
                ),
                const SizedBox(width: 16),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Wrap(spacing: 10, runSpacing: 6, crossAxisAlignment: WrapCrossAlignment.center, children: [
                      Text(v.immatriculation.isEmpty ? 'Sans plaque' : v.immatriculation,
                          key: const Key('plaque-fiche-vehicule'),
                          style: theme.textTheme.titleLarge?.copyWith(
                              fontWeight: FontWeight.w900, letterSpacing: 1.2, color: scheme.onPrimaryContainer)),
                      pastilleStatutVehicule(v.statut),
                    ]),
                    const SizedBox(height: 4),
                    Text(
                        [
                          v.libelle.isEmpty ? 'Marque et modèle inconnus' : v.libelle,
                          if (v.annee != null) '${v.annee}',
                          if (v.couleurLibelle != null) v.couleurLibelle!,
                        ].join(' · '),
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onPrimaryContainer)),
                  ]),
                ),
              ]),
            ),
            if (!v.aJour) ...[
              espaceGestion,
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(14)),
                child: Row(children: [
                  Icon(Icons.cloud_off_rounded, color: scheme.onErrorContainer),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Text(
                        'Yango ne répond pas : fiche tirée de la copie locale du parc, modification indisponible '
                        'pour le moment.',
                        style: TextStyle(color: scheme.onErrorContainer, fontWeight: FontWeight.w600)),
                  ),
                ]),
              ),
            ],
            espaceGestion,
            GrilleIndicateurs(largeurMin: 190, children: [
              IndicateurGestion(icone: Icons.directions_car_outlined, libelle: 'Marque et modèle',
                  valeur: v.libelle.isEmpty ? '—' : v.libelle),
              IndicateurGestion(icone: Icons.event_outlined, libelle: 'Année', valeur: v.annee?.toString() ?? '—'),
              IndicateurGestion(icone: Icons.palette_outlined, libelle: 'Couleur', valeur: v.couleurLibelle ?? '—'),
              IndicateurGestion(icone: Icons.settings_outlined, libelle: 'Boîte de vitesses',
                  valeur: v.boite?.libelle ?? '—'),
              IndicateurGestion(icone: Icons.people_alt_outlined, libelle: 'Chauffeurs liés',
                  valeur: '${v.chauffeurs.length}'),
              if (v.indicatif != null)
                IndicateurGestion(icone: Icons.tag_rounded, libelle: 'Indicatif Yango', valeur: v.indicatif!),
            ]),
            espaceGestion,
            Wrap(spacing: 10, runSpacing: 10, children: [
              if (peutModifier)
                FilledButton.icon(
                  key: const Key('bouton-modifier-vehicule'),
                  onPressed: v.aJour
                      ? () async {
                          if (await modifierVehicule(context, ref.read(chauffeurRepositoryProvider), v) != null) {
                            rafraichir();
                          }
                        }
                      : null,
                  icon: const Icon(Icons.edit_outlined),
                  label: const Text('Modifier'),
                ),
              OutlinedButton.icon(
                onPressed: rafraichir,
                icon: const Icon(Icons.refresh_rounded),
                label: const Text('Relire chez Yango'),
              ),
            ]),
            espaceGestion,
            LayoutBuilder(
              builder: (context, contraintes) => contraintes.maxWidth < 900
                  ? Column(children: [chauffeurs, espaceGestion, historique])
                  : Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Expanded(child: chauffeurs),
                      const SizedBox(width: 18),
                      Expanded(child: historique),
                    ]),
            ),
          ],
        );
      },
    );
  }
}
