import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../providers/chauffeur_providers.dart';
import '../widgets/ajout_chauffeur_dialog.dart';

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

  @override
  void dispose() {
    _champ.dispose();
    super.dispose();
  }

  bool get _peutAjouter {
    final s = ref.watch(sessionProvider).valueOrNull;
    return (s?.estAdmin ?? false) || (s?.roles.contains('GESTIONNAIRE') ?? false);
  }

  static String _sansAccents(String s) {
    const de = 'àâäáãçéèêëíìîïñóòôöõúùûüÿ';
    const vers = 'aaaaaceeeeiiiinooooouuuuy';
    final buffer = StringBuffer();
    for (final c in s.toLowerCase().characters) {
      final i = de.indexOf(c);
      buffer.write(i < 0 ? c : vers[i]);
    }
    return buffer.toString();
  }

  bool _correspond(FicheChauffeur c) {
    final texte = _recherche.trim();
    if (texte.isEmpty) return true;
    final chiffres = texte.replaceAll(RegExp(r'\D'), '');
    if (chiffres.length >= 3 && (c.telephone ?? '').replaceAll(RegExp(r'\D'), '').contains(chiffres)) return true;
    final nom = _sansAccents(c.nomComplet);
    return _sansAccents(texte).split(RegExp(r'\s+')).every(nom.contains);
  }

  int _comparer(FicheChauffeur a, FicheChauffeur b) {
    final r = switch (_tri) {
      _Colonne.nom => _sansAccents(nomDeFamilleDabord(a)).compareTo(_sansAccents(nomDeFamilleDabord(b))),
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
                    if (f == FiltreChauffeurs.tous || f == _filtre || compteurs[f]! > 0) (f, '${f.libelle}  ${compteurs[f]}'),
                ],
                selection: _filtre,
                onChanged: (f) => setState(() => _filtre = f),
              ),
              const SizedBox(height: 14),
              _barreOutils(context, lignes.length),
              const SizedBox(height: 14),
              _Tableau(
                lignes: lignes,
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

  Widget _barreOutils(BuildContext context, int nombre) {
    final scheme = Theme.of(context).colorScheme;
    final compteur = Container(
      key: const Key('compteur-chauffeurs'),
      margin: const EdgeInsets.only(left: 8, right: 4),
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(color: scheme.surfaceContainerHigh, borderRadius: BorderRadius.circular(20)),
      child: Row(mainAxisSize: MainAxisSize.min, children: [
        Icon(Icons.person_rounded, size: 16, color: scheme.onSurfaceVariant),
        const SizedBox(width: 4),
        Text('$nombre', style: TextStyle(fontWeight: FontWeight.w700, color: scheme.onSurfaceVariant)),
      ]),
    );
    final recherche = TextField(
      key: const Key('recherche-chauffeurs'),
      controller: _champ,
      decoration: decorationChampPremium(context, hint: 'Recherche par nom ou téléphone', icone: Icons.search_rounded,
              suffixe: _recherche.isEmpty
                  ? null
                  : IconButton(
                      tooltip: 'Effacer',
                      icon: const Icon(Icons.close_rounded),
                      onPressed: () {
                        _champ.clear();
                        setState(() => _recherche = '');
                      },
                    ))
          .copyWith(prefixIcon: compteur, prefixIconConstraints: const BoxConstraints()),
      inputFormatters: [
        FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '+.-]", unicode: true)),
        LengthLimitingTextInputFormatter(60),
      ],
      textInputAction: TextInputAction.search,
      onChanged: (v) => setState(() => _recherche = v),
    );
    final ajout = _peutAjouter
        ? FilledButton.icon(
            key: const Key('bouton-nouveau-chauffeur'),
            onPressed: () async {
              final id = await ajouterChauffeur(context, ref.read(chauffeurRepositoryProvider));
              if (id != null && context.mounted) context.go('/gestion/inscriptions/$id');
            },
            icon: const Icon(Icons.person_add_alt_1_rounded),
            label: const Text('Ajouter un chauffeur'),
          )
        : null;
    if (MediaQuery.sizeOf(context).width < 700) {
      return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        recherche,
        if (ajout != null) ...[const SizedBox(height: 10), Align(alignment: Alignment.centerRight, child: ajout)],
      ]);
    }
    return Row(children: [
      Expanded(
        child: Align(
          alignment: Alignment.centerLeft,
          child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 420), child: recherche),
        ),
      ),
      if (ajout != null) ...[const SizedBox(width: 12), ajout],
    ]);
  }
}

/// Tableau des chauffeurs : en-têtes triables sur grand écran, lignes compactes sur petit écran.
class _Tableau extends StatelessWidget {
  const _Tableau({
    required this.lignes,
    required this.tri,
    required this.croissant,
    required this.onTri,
    required this.vide,
  });

  final List<FicheChauffeur> lignes;
  final _Colonne tri;
  final bool croissant;
  final ValueChanged<_Colonne> onTri;
  final String vide;

  static const _flex = {_Colonne.nom: 5, _Colonne.telephone: 3, _Colonne.niveau: 2, _Colonne.solde: 3};

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final large = MediaQuery.sizeOf(context).width >= 900;
    if (lignes.isEmpty) return ListeGestion(lignes: const [], vide: vide);
    return CarteGestion(
      padding: EdgeInsets.zero,
      child: Column(children: [
        if (large) _entetes(context),
        for (var i = 0; i < lignes.length; i++) ...[
          if (i > 0 || large) Divider(height: 1, indent: 20, endIndent: 20, color: scheme.outlineVariant.withValues(alpha: 0.5)),
          large ? _LigneLarge(lignes[i], flex: _flex) : _LigneEtroite(lignes[i]),
        ],
      ]),
    );
  }

  Widget _entetes(BuildContext context) {
    final theme = Theme.of(context);
    final style = theme.textTheme.labelLarge?.copyWith(color: theme.colorScheme.onSurfaceVariant);
    Widget entete(_Colonne c, String libelle) => Expanded(
          flex: _flex[c]!,
          child: Align(
            alignment: Alignment.centerLeft,
            child: InkWell(
              key: Key('tri-${c.name}'),
              borderRadius: BorderRadius.circular(8),
              onTap: () => onTri(c),
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 6),
                child: Row(mainAxisSize: MainAxisSize.min, children: [
                  Flexible(
                    child: Text(libelle,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: style?.copyWith(fontWeight: tri == c ? FontWeight.w800 : FontWeight.w600)),
                  ),
                  const SizedBox(width: 4),
                  Icon(
                    tri != c ? Icons.unfold_more_rounded : (croissant ? Icons.arrow_upward_rounded : Icons.arrow_downward_rounded),
                    size: 16,
                    color: tri == c ? theme.colorScheme.primary : theme.colorScheme.outline,
                  ),
                ]),
              ),
            ),
          ),
        );
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 6),
      child: Row(children: [
        entete(_Colonne.nom, 'Nom complet'),
        entete(_Colonne.telephone, 'Numéro de téléphone'),
        entete(_Colonne.niveau, 'Niveau'),
        entete(_Colonne.solde, 'Solde et limite'),
      ]),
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
            _Presence(licencie ? 'Licencié' : presence, licencie ? Colors.red : teinte),
            if (inactif) const _Presence('Inactif', Colors.blueGrey),
          ]),
        ]),
      ),
    ]);
  }
}

/// Pastille compacte : point coloré et libellé, sur fond neutre.
class _Presence extends StatelessWidget {
  const _Presence(this.texte, this.couleur);

  final String texte;
  final Color couleur;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(color: scheme.surfaceContainerHigh, borderRadius: BorderRadius.circular(6)),
      child: Row(mainAxisSize: MainAxisSize.min, children: [
        Container(width: 7, height: 7, decoration: BoxDecoration(color: couleur, shape: BoxShape.circle)),
        const SizedBox(width: 5),
        Text(texte, style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: scheme.onSurface)),
      ]),
    );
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

class _LigneLarge extends StatelessWidget {
  const _LigneLarge(this.c, {required this.flex});

  final FicheChauffeur c;
  final Map<_Colonne, int> flex;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return InkWell(
      key: Key('ligne-chauffeur-${c.id}'),
      onTap: () => context.go('/gestion/chauffeurs/${c.id}'),
      hoverColor: theme.colorScheme.onSurface.withValues(alpha: 0.04),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
        child: Row(children: [
          Expanded(flex: flex[_Colonne.nom]!, child: _Identite(c)),
          Expanded(
              flex: flex[_Colonne.telephone]!,
              child: Text(telephoneLisible(c.telephone), style: theme.textTheme.bodyLarge)),
          Expanded(flex: flex[_Colonne.niveau]!, child: Text(niveau(c.niveau), style: theme.textTheme.bodyMedium)),
          Expanded(flex: flex[_Colonne.solde]!, child: _Solde(c)),
        ]),
      ),
    );
  }
}

class _LigneEtroite extends StatelessWidget {
  const _LigneEtroite(this.c);

  final FicheChauffeur c;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return InkWell(
      key: Key('ligne-chauffeur-${c.id}'),
      onTap: () => context.go('/gestion/chauffeurs/${c.id}'),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
        child: Row(children: [
          Expanded(child: _Identite(c)),
          const SizedBox(width: 10),
          Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
            _Solde(c, alignement: WrapAlignment.end),
            const SizedBox(height: 4),
            Text(telephoneLisible(c.telephone),
                style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
          ]),
        ]),
      ),
    );
  }
}
