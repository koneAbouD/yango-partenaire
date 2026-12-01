import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/tableau_gestion.dart';
import '../../../prospection/domain/entities/vehicule_apporte.dart';
import '../../../prospection/presentation/providers/prospection_providers.dart';
import '../../domain/entities/gestion_parc.dart';
import '../providers/chauffeur_providers.dart';
import 'ajout_vehicule_page.dart';
import '../widgets/champs_vehicule.dart';

/// Véhicules du parc Yango (copie synchronisée au démarrage et chaque nuit), en tableau à l'image de la liste des
/// chauffeurs : tout le parc chargé d'un coup, onglets par statut à compteurs, recherche pendant la frappe (plaque
/// avec ou sans tirets, marque, modèle, chauffeur), tri par colonne ; ajout d'un véhicule (ADR 0021, 0023).
class VehiculesParcPage extends ConsumerStatefulWidget {
  const VehiculesParcPage({super.key});

  @override
  ConsumerState<VehiculesParcPage> createState() => _VehiculesParcPageState();
}

/// Onglets de la liste : statut Yango du véhicule (`park_profile.status`), ou absence de chauffeur lié.
enum FiltreVehicules {
  tous('Tous'),
  enService('En service'),
  sansChauffeur('Sans chauffeur'),
  enReparation('En réparation'),
  aLArret('À l\'arrêt'),
  enTraitement('En traitement');

  const FiltreVehicules(this.libelle);

  final String libelle;

  bool retient(VehiculeParc v) => switch (this) {
        tous => true,
        enService => v.statut == 'working',
        sansChauffeur => v.conducteurs.isEmpty || v.statut == 'no_driver',
        enReparation => v.statut == 'repairing',
        aLArret => v.statut == 'not_working',
        enTraitement => v.statut == 'pending',
      };
}

enum _Colonne { plaque, vehicule, annee, couleur, chauffeur }

/// Teinte du statut Yango d'un véhicule, pour la pastille à point.
Color _teinteStatut(String? statut) => switch (statut) {
      'working' => Colors.green,
      'repairing' => Colors.orange,
      'no_driver' => Colors.blueGrey,
      'pending' => Colors.amber,
      _ => Colors.grey,
    };

class _VehiculesParcPageState extends ConsumerState<VehiculesParcPage> {
  final _champ = TextEditingController();
  String _recherche = '';
  FiltreVehicules _filtre = FiltreVehicules.tous;
  _Colonne _tri = _Colonne.plaque;
  bool _croissant = true;

  static const _colonnes = [
    ColonneTableau(_Colonne.plaque, 'Plaque', flex: 4),
    ColonneTableau(_Colonne.vehicule, 'Véhicule', flex: 4),
    ColonneTableau(_Colonne.annee, 'Année', flex: 2),
    ColonneTableau(_Colonne.couleur, 'Couleur', flex: 2),
    ColonneTableau(_Colonne.chauffeur, 'Chauffeur', flex: 4),
  ];

  @override
  void dispose() {
    _champ.dispose();
    super.dispose();
  }

  bool _correspond(VehiculeParc v) {
    final texte = _recherche.trim();
    if (texte.isEmpty) return true;
    final plaque = Saisies.normaliserPlaque(texte);
    if (plaque.length >= 2 && Saisies.normaliserPlaque(v.immatriculation).contains(plaque)) return true;
    final cible = sansAccents([v.libelle, ...v.conducteurs].join(' '));
    return sansAccents(texte).split(RegExp(r'\s+')).every(cible.contains);
  }

  int _comparer(VehiculeParc a, VehiculeParc b) {
    final r = switch (_tri) {
      _Colonne.plaque => a.immatriculation.compareTo(b.immatriculation),
      _Colonne.vehicule => sansAccents(a.libelle).compareTo(sansAccents(b.libelle)),
      _Colonne.annee => (a.annee ?? 0).compareTo(b.annee ?? 0),
      _Colonne.couleur => (a.couleurLibelle ?? '').compareTo(b.couleurLibelle ?? ''),
      _Colonne.chauffeur => _premier(a).compareTo(_premier(b)),
    };
    return _croissant ? r : -r;
  }

  /// Les véhicules sans chauffeur en dernier, dans le tri croissant.
  static String _premier(VehiculeParc v) => v.conducteurs.isEmpty ? '\u{10FFFF}' : sansAccents(v.conducteurs.first);

  void _trierPar(_Colonne colonne) => setState(() {
        _croissant = _tri == colonne ? !_croissant : colonne != _Colonne.annee;
        _tri = colonne;
      });

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider).valueOrNull;
    final peutAjouter = (session?.estAdmin ?? false) || (session?.roles.contains('GESTIONNAIRE') ?? false);
    final parc = ref.watch(vehiculesListeProvider);
    final theme = Theme.of(context);
    return ContenuGestion(
      onRefresh: () => ref.refresh(vehiculesListeProvider.future),
      children: [
        if (peutAjouter) const _DemandesVehicule(),
        Asynchrone(
          valeur: parc,
          reessayer: () => ref.invalidate(vehiculesListeProvider),
          donnees: (tous) {
            final compteurs = {for (final f in FiltreVehicules.values) f: tous.where(f.retient).length};
            final lignes = tous.where((v) => _filtre.retient(v) && _correspond(v)).toList()..sort(_comparer);
            return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              FiltresGestion<FiltreVehicules>(
                options: [
                  for (final f in FiltreVehicules.values)
                    if (f == FiltreVehicules.tous || f == _filtre || compteurs[f]! > 0)
                      (f, '${f.libelle}  ${compteurs[f]}'),
                ],
                selection: _filtre,
                onChanged: (f) => setState(() => _filtre = f),
              ),
              const SizedBox(height: 14),
              BarreRechercheGestion(
                cleChamp: const Key('recherche-vehicules'),
                controleur: _champ,
                indication: 'Plaque, marque, modèle ou chauffeur',
                filtres: [
                  FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '+./-]", unicode: true)),
                  LengthLimitingTextInputFormatter(40),
                ],
                onChanged: (v) => setState(() => _recherche = v),
                nombre: lignes.length,
                icone: Icons.directions_car_rounded,
                action: peutAjouter
                    ? FilledButton.icon(
                        key: const Key('bouton-nouveau-vehicule'),
                        onPressed: () async {
                          if (await ajouterVehicule(context, ref.read(chauffeurRepositoryProvider))) {
                            ref.invalidate(vehiculesListeProvider);
                            ref.invalidate(vehiculesParcProvider);
                          }
                        },
                        icon: const Icon(Icons.add_rounded),
                        label: const Text('Ajouter un véhicule'),
                      )
                    : null,
              ),
              const SizedBox(height: 14),
              TableauGestion<_Colonne, VehiculeParc>(
                colonnes: _colonnes,
                lignes: lignes,
                cellules: (v) => [
                  _Plaque(v),
                  Text(v.libelle.isEmpty ? '—' : v.libelle, style: theme.textTheme.bodyLarge),
                  Text(v.annee?.toString() ?? '—', style: theme.textTheme.bodyMedium),
                  _Couleur(v),
                  _Chauffeurs(v),
                ],
                compacte: (v) => Row(children: [
                  Expanded(child: _Plaque(v)),
                  const SizedBox(width: 10),
                  Flexible(
                    child: Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
                      Text([v.libelle, if (v.annee != null) '${v.annee}'].where((t) => t.isNotEmpty).join(' · '),
                          maxLines: 1, overflow: TextOverflow.ellipsis, style: theme.textTheme.bodyMedium),
                      const SizedBox(height: 4),
                      _Chauffeurs(v, alignement: TextAlign.end),
                    ]),
                  ),
                ]),
                cle: (v) => 'vehicule-${v.yangoCarId}',
                onTap: (v) => context.go('/gestion/vehicules/${Uri.encodeComponent(v.yangoCarId)}'),
                tri: _tri,
                croissant: _croissant,
                onTri: _trierPar,
                vide: tous.isEmpty
                    ? 'Aucun véhicule synchronisé'
                    : _recherche.isNotEmpty
                        ? 'Aucun véhicule ne correspond à « $_recherche »'
                        : 'Aucun véhicule dans « ${_filtre.libelle} »',
              ),
              const SizedBox(height: 12),
              NoteGestion(tous.length >= limiteListeVehicules
                  ? 'Seuls les $limiteListeVehicules premiers véhicules par plaque sont chargés ; la recherche globale '
                      '(Ctrl K) interroge tout le parc.'
                  : 'Liste synchronisée avec Yango au démarrage et chaque nuit.'),
            ]);
          },
        ),
      ],
    );
  }
}

/// Avatar, plaque et pastille du statut Yango.
class _Plaque extends StatelessWidget {
  const _Plaque(this.v);

  final VehiculeParc v;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Row(children: [
      AvatarInitiales('', icone: Icons.directions_car_rounded),
      const SizedBox(width: 12),
      Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(v.immatriculation,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1.2)),
          const SizedBox(height: 4),
          PastillePoint(statutsVehicule[v.statut] ?? 'Statut inconnu', _teinteStatut(v.statut)),
        ]),
      ),
    ]);
  }
}

/// Pastille de la teinte et libellé français de la couleur Yango.
class _Couleur extends StatelessWidget {
  const _Couleur(this.v);

  final VehiculeParc v;

  @override
  Widget build(BuildContext context) {
    final libelle = v.couleurLibelle;
    if (libelle == null) return const Text('—');
    final teinte = ChampsVehicule.teintes[CouleurVehicule.values.where((c) => c.libelle == libelle).firstOrNull];
    return Row(children: [
      if (teinte != null) ...[
        Container(
          width: 14,
          height: 14,
          decoration: BoxDecoration(
            color: teinte,
            shape: BoxShape.circle,
            border: Border.all(color: Colors.black.withValues(alpha: 0.15)),
          ),
        ),
        const SizedBox(width: 8),
      ],
      Flexible(child: Text(libelle, maxLines: 1, overflow: TextOverflow.ellipsis)),
    ]);
  }
}

/// Chauffeurs liés au véhicule, ou « Aucun chauffeur lié » en orange.
class _Chauffeurs extends StatelessWidget {
  const _Chauffeurs(this.v, {this.alignement = TextAlign.start});

  final VehiculeParc v;
  final TextAlign alignement;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return v.conducteurs.isEmpty
        ? Text('Aucun chauffeur lié',
            textAlign: alignement,
            style: theme.textTheme.bodyMedium?.copyWith(color: Colors.orange.shade800, fontWeight: FontWeight.w600))
        : Text(v.conducteurs.join(', '),
            textAlign: alignement,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            style: theme.textTheme.bodyMedium);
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
    return Padding(
      padding: const EdgeInsets.only(bottom: 18),
      child: CarteGestion(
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
      ),
    );
  }
}
