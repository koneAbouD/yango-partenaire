import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../chauffeur/presentation/providers/chauffeur_providers.dart';
import '../../domain/entities/etape_inscription.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';

/// Ce qu'apportent les prospecteurs : un chauffeur (dossier) ou un véhicule pour un chauffeur déjà créé.
enum TypeInscription { chauffeurs, vehicules }

/// Inscriptions des prospecteurs (back-office), chauffeurs et véhicules traités de la même façon : un sélecteur de
/// type avec le nombre de demandes à valider, puis les mêmes étapes (à valider, créés chez Yango, échecs et refus,
/// tous) — chaque étape regroupe les statuts propres au type ([EtapeInscription]).
class InscriptionsPage extends ConsumerStatefulWidget {
  const InscriptionsPage({super.key, this.type = TypeInscription.chauffeurs});

  final TypeInscription type;

  @override
  ConsumerState<InscriptionsPage> createState() => _InscriptionsPageState();
}

class _InscriptionsPageState extends ConsumerState<InscriptionsPage> {
  late TypeInscription _type = widget.type;
  EtapeInscription _etape = EtapeInscription.aValider;

  @override
  void didUpdateWidget(InscriptionsPage ancien) {
    super.didUpdateWidget(ancien);
    if (ancien.type != widget.type) _type = widget.type;
  }

  static String _avecCompte(String libelle, int? n) => n == null || n == 0 ? libelle : '$libelle · $n';

  @override
  Widget build(BuildContext context) {
    final chauffeursAValider = ref.watch(inscriptionsParEtapeProvider(EtapeInscription.aValider)).valueOrNull?.length;
    final vehiculesAValider = ref
        .watch(demandesVehiculeParEtapeProvider(EtapeInscription.aValider))
        .valueOrNull
        ?.length;
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(28, 0, 28, 8),
          child: Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: largeurMaxGestion),
              child: Align(
                alignment: Alignment.centerLeft,
                child: Wrap(
                  spacing: 12,
                  runSpacing: 8,
                  children: [
                    FiltresGestion<TypeInscription>(
                      key: const Key('type-inscription'),
                      options: [
                        (TypeInscription.chauffeurs, _avecCompte('Chauffeurs', chauffeursAValider)),
                        (TypeInscription.vehicules, _avecCompte('Véhicules', vehiculesAValider)),
                      ],
                      selection: _type,
                      onChanged: (t) => setState(() => _type = t),
                    ),
                    FiltresGestion<EtapeInscription>(
                      key: const Key('etape-inscription'),
                      options: [for (final e in EtapeInscription.values) (e, e.filtre)],
                      selection: _etape,
                      onChanged: (e) => setState(() => _etape = e),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
        Expanded(
          child: switch (_type) {
            TypeInscription.chauffeurs => _Chauffeurs(_etape, key: ValueKey(('c', _etape))),
            TypeInscription.vehicules => _Vehicules(_etape, key: ValueKey(('v', _etape))),
          },
        ),
      ],
    );
  }
}

String _compte(int n, String unite) => '$n $unite${n > 1 ? 's' : ''}';

class _Chauffeurs extends ConsumerWidget {
  const _Chauffeurs(this.etape, {super.key});

  final EtapeInscription etape;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final inscriptions = ref.watch(inscriptionsParEtapeProvider(etape));
    final scheme = Theme.of(context).colorScheme;
    return Asynchrone(
      valeur: inscriptions,
      reessayer: () => ref.invalidate(inscriptionsParEtapeProvider(etape)),
      donnees: (liste) => ContenuGestion(
        onRefresh: () => ref.refresh(inscriptionsParEtapeProvider(etape).future),
        children: [
          ListeGestion(
            titre: 'Chauffeurs · ${etape.titre.toLowerCase()}',
            sousTitre: liste.isEmpty ? null : _compte(liste.length, 'dossier'),
            vide: etape.vide,
            lignes: [
              for (final d in liste)
                LigneGestion(
                  avatar: d.signauxFraude.isEmpty
                      ? AvatarInitiales(d.nomComplet)
                      : AvatarInitiales('', icone: Icons.warning_amber_rounded, couleur: scheme.errorContainer),
                  titre: d.nomComplet,
                  badge: Wrap(
                    spacing: 6,
                    runSpacing: 4,
                    children: [
                      if (etape != EtapeInscription.aValider) PastilleInscription(d.statut),
                      if (d.signauxFraude.isNotEmpty)
                        PastilleStatutPremium(texte: 'Signal : ${d.signauxFraude.join(', ')}', couleur: Colors.red),
                      if (!d.documentsComplets)
                        const PastilleStatutPremium(texte: 'Photos manquantes', couleur: Colors.orange),
                      if (d.vehicule != null)
                        const PastilleStatutPremium(texte: 'Avec véhicule', couleur: Colors.blueGrey),
                    ],
                  ),
                  sousTitre: '${d.telephoneMasque} · soumis le ${dateHeure(d.soumiseLe)}',
                  onTap: () => context.go('/gestion/inscriptions/${d.id}'),
                ),
            ],
          ),
        ],
      ),
    );
  }
}

/// Véhicules demandés par les prospecteurs non autorisés à créer sans validation (ADR 0025) : accepter crée le
/// véhicule chez Yango et le lie au chauffeur ; un clic ouvre le dossier du chauffeur.
class _Vehicules extends ConsumerWidget {
  const _Vehicules(this.etape, {super.key});

  final EtapeInscription etape;

  void _rafraichir(WidgetRef ref) {
    ref.invalidate(demandesVehiculeParEtapeProvider);
    ref.invalidate(demandesVehiculeProvider);
    ref.invalidate(vehiculesParcProvider);
    ref.invalidate(vehiculesListeProvider);
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final demandes = ref.watch(demandesVehiculeParEtapeProvider(etape));
    final depot = ref.read(prospectionRepositoryProvider);
    final scheme = Theme.of(context).colorScheme;
    return Asynchrone(
      valeur: demandes,
      reessayer: () => ref.invalidate(demandesVehiculeParEtapeProvider(etape)),
      donnees: (liste) => ContenuGestion(
        onRefresh: () => ref.refresh(demandesVehiculeParEtapeProvider(etape).future),
        children: [
          if (etape == EtapeInscription.aValider)
            const NoteGestion(
              'Les véhicules apportés avec un dossier de chauffeur sont créés avec lui ; ceux des '
              'prospecteurs autorisés à créer sans validation vont directement au parc.',
            ),
          if (etape == EtapeInscription.aValider) espaceGestion,
          ListeGestion(
            titre: 'Véhicules · ${etape.titre.toLowerCase()}',
            sousTitre: liste.isEmpty ? null : _compte(liste.length, 'demande'),
            vide: etape.vide,
            lignes: [
              for (final d in liste)
                LigneGestion(
                  key: Key('demande-vehicule-${d.id}'),
                  avatar: AvatarInitiales('', icone: Icons.directions_car_rounded),
                  titre: '${d.immatriculation} · ${d.libelle}',
                  badge: etape == EtapeInscription.aValider || d.etat == null ? null : PastilleDemandeVehicule(d.etat!),
                  sousTitre: [
                    '${d.annee}',
                    if (d.couleur != null) d.couleur!.libelle,
                    'pour ${d.chauffeur ?? '?'}',
                    'demandé par ${d.prospecteur ?? '?'} le ${dateHeure(d.creeLe)}',
                    if (d.decideLe != null) '${d.etat?.libelle.toLowerCase() ?? 'traité'} le ${dateHeure(d.decideLe!)}',
                    if (d.motif != null && d.motif!.isNotEmpty) 'motif : ${d.motif}',
                  ].join(' · '),
                  onTap: d.inscriptionId == null ? null : () => context.go('/gestion/inscriptions/${d.inscriptionId}'),
                  trailing: !d.enAttente
                      ? null
                      : Wrap(
                          spacing: 8,
                          children: [
                            OutlinedButton.icon(
                              onPressed: () async {
                                final motif = await demanderTexte(
                                  context,
                                  titre: 'Refuser le véhicule',
                                  libelle: 'Motif',
                                );
                                if (motif == null || !context.mounted) return;
                                if (await executer(
                                  context,
                                  () => depot.refuserDemandeVehicule(d.id, motif).ouEchec(),
                                  succes: 'Demande refusée',
                                )) {
                                  _rafraichir(ref);
                                }
                              },
                              icon: Icon(Icons.close_rounded, size: 18, color: scheme.error),
                              label: Text('Refuser', style: TextStyle(color: scheme.error)),
                            ),
                            FilledButton.icon(
                              key: Key('accepter-demande-${d.id}'),
                              onPressed: () async {
                                if (await executer(
                                  context,
                                  () => depot.accepterDemandeVehicule(d.id).ouEchec(),
                                  succes: 'Véhicule ${d.immatriculation} créé chez Yango et lié',
                                )) {
                                  _rafraichir(ref);
                                }
                              },
                              icon: const Icon(Icons.check_rounded, size: 18),
                              label: const Text('Accepter'),
                            ),
                          ],
                        ),
                ),
            ],
          ),
        ],
      ),
    );
  }
}
