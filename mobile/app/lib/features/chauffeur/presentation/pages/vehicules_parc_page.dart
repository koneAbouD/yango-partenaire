import '../../../../core/error/failure.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../prospection/domain/entities/profil_chauffeur.dart';
import '../../../prospection/presentation/providers/prospection_providers.dart';
import '../providers/chauffeur_providers.dart';
import '../widgets/ajout_vehicule_dialog.dart';

/// Véhicules du parc Yango (copie synchronisée au démarrage et chaque nuit) : recherche tolérante par plaque, marque
/// ou modèle, chauffeurs liés, ajout d'un véhicule (ADR 0021, 0023).
class VehiculesParcPage extends ConsumerStatefulWidget {
  const VehiculesParcPage({super.key});

  @override
  ConsumerState<VehiculesParcPage> createState() => _VehiculesParcPageState();
}

class _VehiculesParcPageState extends ConsumerState<VehiculesParcPage> {
  String _recherche = '';
  final _champ = TextEditingController();

  @override
  void dispose() {
    _champ.dispose();
    super.dispose();
  }

  static (String, MaterialColor) _statut(String? s) => switch (s) {
        'working' => ('En service', Colors.green),
        'not_working' => ('À l\'arrêt', Colors.grey),
        'repairing' => ('En réparation', Colors.orange),
        'no_driver' => ('Sans chauffeur', Colors.blueGrey),
        'pending' => ('En traitement', Colors.amber),
        _ => ('Statut inconnu', Colors.grey),
      };

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider).valueOrNull;
    final peutAjouter = (session?.estAdmin ?? false) || (session?.roles.contains('GESTIONNAIRE') ?? false);
    final vehicules = ref.watch(vehiculesParcProvider(_recherche));
    return ContenuGestion(
      onRefresh: () => ref.refresh(vehiculesParcProvider(_recherche).future),
      children: [
        TextField(
          controller: _champ,
          textInputAction: TextInputAction.search,
          inputFormatters: [
            FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '+./-]", unicode: true)),
            LengthLimitingTextInputFormatter(40),
          ],
          decoration: decorationChampPremium(context,
              hint: 'Plaque (avec ou sans tirets), marque ou modèle',
              icone: Icons.search_rounded,
              suffixe: _recherche.isEmpty
                  ? null
                  : IconButton(
                      tooltip: 'Effacer',
                      icon: const Icon(Icons.close_rounded),
                      onPressed: () {
                        _champ.clear();
                        setState(() => _recherche = '');
                      },
                    )),
          onSubmitted: (v) => setState(() => _recherche = Saisies.nettoyer(v)),
        ),
        espaceGestion,
        if (peutAjouter) ...[const _DemandesVehicule(), espaceGestion],
        Asynchrone(
          valeur: vehicules,
          reessayer: () => ref.invalidate(vehiculesParcProvider(_recherche)),
          donnees: (liste) => ListeGestion(
            titre: _recherche.isEmpty ? 'Véhicules du parc' : 'Résultats pour « $_recherche »',
            sousTitre: liste.isEmpty
                ? null
                : '${liste.length} véhicule${liste.length > 1 ? 's' : ''} · liste synchronisée avec Yango',
            action: peutAjouter
                ? FilledButton.icon(
                    key: const Key('bouton-nouveau-vehicule'),
                    onPressed: () async {
                      if (await ajouterVehicule(context, ref.read(chauffeurRepositoryProvider))) {
                        ref.invalidate(vehiculesParcProvider);
                      }
                    },
                    icon: const Icon(Icons.add_rounded),
                    label: const Text('Ajouter un véhicule'),
                  )
                : null,
            vide: _recherche.isEmpty ? 'Aucun véhicule synchronisé' : 'Aucun véhicule ne correspond',
            lignes: [
              for (final v in liste)
                LigneGestion(
                  avatar: AvatarInitiales('', icone: Icons.directions_car_rounded),
                  titre: v.immatriculation,
                  badge: PastilleStatutPremium(texte: _statut(v.statut).$1, couleur: _statut(v.statut).$2),
                  sousTitre: [
                    if (v.libelle.isNotEmpty) v.libelle,
                    if (v.annee != null) '${v.annee}',
                    if (v.couleurLibelle != null) v.couleurLibelle!,
                    v.conducteurs.isEmpty ? 'Aucun chauffeur lié' : 'Chauffeur : ${v.conducteurs.join(', ')}',
                  ].join(' · '),
                ),
            ],
          ),
        ),
      ],
    );
  }
}

/// Nouveaux véhicules demandés par les prospecteurs non autorisés à créer sans validation (ADR 0025). Masquée
/// quand il n'y en a aucune.
class _DemandesVehicule extends ConsumerWidget {
  const _DemandesVehicule();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final demandes = ref.watch(demandesVehiculeProvider).valueOrNull ?? const <DemandeVehicule>[];
    if (demandes.isEmpty) return const SizedBox.shrink();
    final depot = ref.read(prospectionRepositoryProvider);
    final scheme = Theme.of(context).colorScheme;
    return ListeGestion(
      titre: 'Demandes des prospecteurs',
      sousTitre: 'Accepter crée le véhicule chez Yango et le lie au chauffeur',
      vide: '',
      lignes: [
        for (final d in demandes)
          LigneGestion(
            key: Key('demande-vehicule-${d.id}'),
            avatar: AvatarInitiales('', icone: Icons.hourglass_top_rounded, couleur: Colors.orange.shade100),
            titre: '${d.immatriculation} · ${d.libelle}',
            sousTitre: '${d.annee}${d.couleur == null ? '' : ' · ${d.couleur!.libelle}'} · pour ${d.chauffeur ?? '?'}'
                ' · demandé par ${d.prospecteur ?? '?'} le ${dateHeure(d.creeLe)}',
            trailing: Wrap(spacing: 8, children: [
              OutlinedButton.icon(
                onPressed: () async {
                  final motif = await demanderTexte(context, titre: 'Refuser le véhicule', libelle: 'Motif');
                  if (motif == null || !context.mounted) return;
                  if (await executer(context, () => depot.refuserDemandeVehicule(d.id, motif).ouEchec(),
                      succes: 'Demande refusée')) {
                    ref.invalidate(demandesVehiculeProvider);
                  }
                },
                icon: Icon(Icons.close_rounded, size: 18, color: scheme.error),
                label: Text('Refuser', style: TextStyle(color: scheme.error)),
              ),
              FilledButton.icon(
                key: Key('accepter-demande-${d.id}'),
                onPressed: () async {
                  if (await executer(context, () => depot.accepterDemandeVehicule(d.id).ouEchec(),
                      succes: 'Véhicule ${d.immatriculation} créé chez Yango et lié')) {
                    ref.invalidate(demandesVehiculeProvider);
                    ref.invalidate(vehiculesParcProvider);
                  }
                },
                icon: const Icon(Icons.check_rounded, size: 18),
                label: const Text('Accepter'),
              ),
            ]),
          ),
      ],
    );
  }
}
