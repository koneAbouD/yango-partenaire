import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../prospection/presentation/providers/prospection_providers.dart';
import '../providers/chauffeur_providers.dart';
import '../../domain/entities/gestion_parc.dart';
import '../widgets/ajout_vehicule_dialog.dart';
import '../widgets/fiche_vehicule_dialog.dart';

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

  static (String, MaterialColor) _statut(String? s) => (
        statutsVehicule[s] ?? 'Statut inconnu',
        switch (s) {
          'working' => Colors.green,
          'repairing' => Colors.orange,
          'no_driver' => Colors.blueGrey,
          'pending' => Colors.amber,
          _ => Colors.grey,
        },
      );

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
                  key: Key('ligne-vehicule-${v.yangoCarId}'),
                  avatar: AvatarInitiales('', icone: Icons.directions_car_rounded),
                  titre: v.immatriculation,
                  onTap: () async {
                    if (await ouvrirFicheVehicule(context, ref.read(chauffeurRepositoryProvider), v.yangoCarId,
                        peutModifier: peutAjouter)) {
                      ref.invalidate(vehiculesParcProvider);
                    }
                  },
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

/// Renvoi vers les inscriptions de véhicules, où se valident les demandes des prospecteurs (ADR 0025). Masqué
/// quand il n'y en a aucune.
class _DemandesVehicule extends ConsumerWidget {
  const _DemandesVehicule();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final n = ref.watch(demandesVehiculeProvider).valueOrNull?.length ?? 0;
    if (n == 0) return const SizedBox.shrink();
    return CarteGestion(
      child: Row(children: [
        AvatarInitiales('', icone: Icons.hourglass_top_rounded, couleur: Colors.orange.shade100),
        const SizedBox(width: 14),
        Expanded(
          child: Text(n > 1
              ? '$n véhicules demandés par les prospecteurs attendent votre validation'
              : 'Un véhicule demandé par un prospecteur attend votre validation'),
        ),
        const SizedBox(width: 12),
        FilledButton.tonalIcon(
          key: const Key('voir-demandes-vehicule'),
          onPressed: () => context.go('/gestion/inscriptions?type=vehicules'),
          icon: const Icon(Icons.arrow_forward_rounded, size: 18),
          label: const Text('Valider'),
        ),
      ]),
    );
  }
}
