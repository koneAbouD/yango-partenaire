import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/tableau_gestion.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../providers/chauffeur_providers.dart';
import 'ajout_chauffeur_page.dart';

/// Liste des chauffeurs du parc (back-office), en tableau : tout le parc est chargé d'un coup, puis filtré par
/// onglets à compteurs, recherché pendant la frappe (nom ou téléphone) et trié par colonne, sans aller-retour.
class ChauffeursPage extends ConsumerStatefulWidget {
  const ChauffeursPage({super.key});

  @override
  ConsumerState<ChauffeursPage> createState() => _ChauffeursPageState();
}

/// Onglets de la liste.
enum FiltreChauffeurs {
  tous('Tous'),
  enLigne('En ligne'),
  enCommande('Commande en cours'),
  soldeNegatif('Solde négatif'),
  inactifs('Inactifs'),
  licencies('Licenciés');

  const FiltreChauffeurs(this.libelle);

  final String libelle;

  bool retient(FicheChauffeur c) => switch (this) {
        tous => c.workStatusYango != 'fired',
        enLigne => c.currentStatusYango == 'free',
        enCommande => _enCommande(c.currentStatusYango),
        soldeNegatif => (c.soldeYango ?? 0) < 0 && c.workStatusYango != 'fired',
        inactifs => c.workStatusYango == 'not_working',
        licencies => c.workStatusYango == 'fired',
      };
}

enum _Colonne { nom, telephone, niveau, solde }

bool _enCommande(String? statut) => statut == 'busy' || (statut?.startsWith('in_order') ?? false);

/// Présence chez Yango : libellé et teinte de la pastille.
(String, Color) presenceYango(String? statut) => switch (statut) {
      'free' => ('En ligne', Colors.green),
      'offline' => ('Hors ligne', Colors.grey),
      _ when _enCommande(statut) => ('Commande en cours', Colors.orange),
      _ => ('Présence inconnue', Colors.grey),
    };

/// « Bamba Hamed » : nom de famille d'abord, comme le tri du serveur.
String nomDeFamilleDabord(FicheChauffeur c) => [c.nom, c.prenom].whereType<String>().join(' ').trim();

/// « +225 05 07 50 30 93 » ; un numéro masqué ou inattendu est rendu tel quel.
String telephoneLisible(String? telephone) {
  if (telephone == null || telephone.isEmpty) return '—';
  final chiffres = telephone.replaceAll(RegExp(r'\D'), '');
  if (chiffres.length != 13 || !chiffres.startsWith('225')) return telephone;
  final local = chiffres.substring(3);
  final paires = [for (var i = 0; i < local.length; i += 2) local.substring(i, i + 2 > local.length ? local.length : i + 2)];
  return '+225 ${paires.join(' ')}';
}

class _ChauffeursPageState extends ConsumerState<ChauffeursPage> {
  final _champ = TextEditingController();
  String _recherche = '';
  FiltreChauffeurs _filtre = FiltreChauffeurs.tous;
  _Colonne _tri = _Colonne.nom;
  bool _croissant = true;

  static const _colonnes = [
    ColonneTableau(_Colonne.nom, 'Nom complet', flex: 5),
    ColonneTableau(_Colonne.telephone, 'Numéro de téléphone', flex: 3),
    ColonneTableau(_Colonne.niveau, 'Niveau', flex: 2),
    ColonneTableau(_Colonne.solde, 'Solde et limite', flex: 3),
  ];

  @override
  void dispose() {
    _champ.dispose();
    super.dispose();
  }

  bool get _peutAjouter {
    final s = ref.watch(sessionProvider).valueOrNull;
    return (s?.estAdmin ?? false) || (s?.roles.contains('GESTIONNAIRE') ?? false);
  }

  bool _correspond(FicheChauffeur c) {
    final texte = _recherche.trim();
    if (texte.isEmpty) return true;
    final chiffres = texte.replaceAll(RegExp(r'\D'), '');
    if (chiffres.length >= 3 && (c.telephone ?? '').replaceAll(RegExp(r'\D'), '').contains(chiffres)) return true;
    final nom = sansAccents(c.nomComplet);
    return sansAccents(texte).split(RegExp(r'\s+')).every(nom.contains);
  }

  int _comparer(FicheChauffeur a, FicheChauffeur b) {
    final r = switch (_tri) {
      _Colonne.nom => sansAccents(nomDeFamilleDabord(a)).compareTo(sansAccents(nomDeFamilleDabord(b))),
      _Colonne.telephone => (a.telephone ?? '').compareTo(b.telephone ?? ''),
      _Colonne.niveau => _rangNiveau(a.niveau).compareTo(_rangNiveau(b.niveau)),
      _Colonne.solde => (a.soldeYango ?? 0).compareTo(b.soldeYango ?? 0),
    };
    return _croissant ? r : -r;
  }

  static int _rangNiveau(String n) => const ['BRONZE', 'ARGENT', 'OR', 'PLATINE'].indexOf(n);

  void _trierPar(_Colonne colonne) => setState(() {
        _croissant = _tri == colonne ? !_croissant : colonne != _Colonne.solde;
        _tri = colonne;
      });

  @override
  Widget build(BuildContext context) {
    final parc = ref.watch(chauffeursParcProvider);
    final theme = Theme.of(context);
    return ContenuGestion(
      onRefresh: () => ref.refresh(chauffeursParcProvider.future),
      children: [
        Asynchrone(
          valeur: parc,
          reessayer: () => ref.invalidate(chauffeursParcProvider),
          donnees: (tous) {
            final compteurs = {for (final f in FiltreChauffeurs.values) f: tous.where(f.retient).length};
            final lignes = tous.where((c) => _filtre.retient(c) && _correspond(c)).toList()..sort(_comparer);
            return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              FiltresGestion<FiltreChauffeurs>(
                options: [
                  for (final f in FiltreChauffeurs.values)
                    if (f == FiltreChauffeurs.tous || f == _filtre || compteurs[f]! > 0)
                      (f, '${f.libelle}  ${compteurs[f]}'),
                ],
                selection: _filtre,
                onChanged: (f) => setState(() => _filtre = f),
              ),
              const SizedBox(height: 14),
              BarreRechercheGestion(
                cleChamp: const Key('recherche-chauffeurs'),
                controleur: _champ,
                indication: 'Recherche par nom ou téléphone',
                filtres: [
                  FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '+.-]", unicode: true)),
                  LengthLimitingTextInputFormatter(60),
                ],
                onChanged: (v) => setState(() => _recherche = v),
                nombre: lignes.length,
                icone: Icons.person_rounded,
                action: _peutAjouter
                    ? FilledButton.icon(
                        key: const Key('bouton-nouveau-chauffeur'),
                        onPressed: () async {
                          final id = await ajouterChauffeur(context, ref.read(chauffeurRepositoryProvider));
                          if (id != null && context.mounted) context.go('/gestion/inscriptions/$id');
                        },
                        icon: const Icon(Icons.person_add_alt_1_rounded),
                        label: const Text('Ajouter un chauffeur'),
                      )
                    : null,
              ),
              const SizedBox(height: 14),
              TableauGestion<_Colonne, FicheChauffeur>(
                colonnes: _colonnes,
                lignes: lignes,
                cellules: (c) => [
                  _Identite(c),
                  Text(telephoneLisible(c.telephone), style: theme.textTheme.bodyLarge),
                  Text(niveau(c.niveau), style: theme.textTheme.bodyMedium),
                  _Solde(c),
                ],
                compacte: (c) => Row(children: [
                  Expanded(child: _Identite(c)),
                  const SizedBox(width: 10),
                  Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
                    _Solde(c, alignement: WrapAlignment.end),
                    const SizedBox(height: 4),
                    Text(telephoneLisible(c.telephone),
                        style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
                  ]),
                ]),
                cle: (c) => 'chauffeur-${c.id}',
                onTap: (c) => context.go('/gestion/chauffeurs/${c.id}'),
                tri: _tri,
                croissant: _croissant,
                onTri: _trierPar,
                vide: _recherche.isNotEmpty
                    ? 'Aucun chauffeur ne correspond à « $_recherche »'
                    : 'Aucun chauffeur dans « ${_filtre.libelle} »',
              ),
              if (tous.length >= limiteListeChauffeurs) ...[
                const SizedBox(height: 12),
                const NoteGestion('Seuls les $limiteListeChauffeurs premiers chauffeurs par ordre alphabétique sont '
                    'chargés ; la recherche globale (Ctrl K) interroge tout le parc.'),
              ],
            ]);
          },
        ),
      ],
    );
  }
}

/// Avatar, nom et pastille de présence.
class _Identite extends StatelessWidget {
  const _Identite(this.c);

  final FicheChauffeur c;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final (presence, teinte) = presenceYango(c.currentStatusYango);
    final licencie = c.workStatusYango == 'fired';
    final inactif = c.workStatusYango == 'not_working';
    return Row(children: [
      AvatarInitiales(c.nomComplet.isEmpty ? '?' : c.nomComplet),
      const SizedBox(width: 12),
      Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(c.nomComplet.isEmpty ? (c.telephone ?? c.id) : nomDeFamilleDabord(c),
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
          const SizedBox(height: 4),
          Wrap(spacing: 6, runSpacing: 4, children: [
            PastillePoint(licencie ? 'Licencié' : presence, licencie ? Colors.red : teinte),
            if (inactif) const PastillePoint('Inactif', Colors.blueGrey),
          ]),
        ]),
      ),
    ]);
  }
}

/// « 14 627 FCFA » (rouge si négatif) suivi de la limite Yango en gris.
class _Solde extends StatelessWidget {
  const _Solde(this.c, {this.alignement = WrapAlignment.start});

  final FicheChauffeur c;
  final WrapAlignment alignement;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final solde = c.soldeYango;
    final negatif = (solde ?? 0) < 0;
    return Wrap(alignment: alignement, spacing: 6, crossAxisAlignment: WrapCrossAlignment.end, children: [
      Text(solde == null ? '—' : fcfa(solde),
          style: TextStyle(
              fontWeight: FontWeight.w700, fontSize: 15, color: negatif ? Colors.red.shade700 : scheme.onSurface)),
      if (c.limiteSoldeYango != null)
        Tooltip(
          message: 'Limite Yango : sous ce solde, plus de commandes',
          child: Text(fcfa(c.limiteSoldeYango!),
              style: TextStyle(fontSize: 13, color: negatif ? Colors.red.shade300 : scheme.outline)),
        ),
    ]);
  }
}
