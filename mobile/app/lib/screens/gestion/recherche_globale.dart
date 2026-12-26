import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/widgets/ui_premium.dart';
import '../../features/chauffeur/domain/entities/fiche_chauffeur.dart';
import '../../features/chauffeur/presentation/providers/chauffeur_providers.dart';
import 'coquille_gestion.dart';

/// Recherche globale (Ctrl K) : une page du back-office ou un chauffeur (nom, téléphone), sans passer par les menus.
/// Sur téléphone, une feuille du bas dans le style de « Plus ».
Future<void> ouvrirRechercheGlobale(BuildContext context, List<DomaineGestion> domaines) {
  final enBas = fenetreEnBas(context);
  Widget recherche(BuildContext _) => Theme(
        data: Theme.of(context),
        child: _RechercheGlobale(domaines: domaines, parent: context, enBas: enBas),
      );
  return enBas
      ? montrerFeuilleBas<void>(context, recherche)
      : showDialog<void>(context: context, barrierColor: Colors.black.withValues(alpha: 0.35), builder: recherche);
}

class _Resultat {
  const _Resultat(this.icone, this.titre, this.sousTitre, this.chemin);

  final IconData icone;
  final String titre;
  final String sousTitre;
  final String chemin;
}

class _RechercheGlobale extends ConsumerStatefulWidget {
  const _RechercheGlobale({required this.domaines, required this.parent, required this.enBas});

  final List<DomaineGestion> domaines;

  /// Contexte de la coquille : la navigation se fait depuis lui, une fois la boîte fermée.
  final BuildContext parent;

  /// Présentée en feuille du bas.
  final bool enBas;

  @override
  ConsumerState<_RechercheGlobale> createState() => _RechercheGlobaleState();
}

class _RechercheGlobaleState extends ConsumerState<_RechercheGlobale> {
  final _saisie = TextEditingController();
  Timer? _attente;
  String _texte = '';
  String _recherche = '';
  int _choix = 0;

  @override
  void dispose() {
    _attente?.cancel();
    _saisie.dispose();
    super.dispose();
  }

  static String _sansAccents(String s) => s
      .toLowerCase()
      .replaceAll(RegExp('[éèêë]'), 'e')
      .replaceAll(RegExp('[àâä]'), 'a')
      .replaceAll(RegExp('[îï]'), 'i')
      .replaceAll(RegExp('[ôö]'), 'o')
      .replaceAll(RegExp('[ùûü]'), 'u')
      .replaceAll('ç', 'c');

  void _changer(String texte) {
    setState(() {
      _texte = texte;
      _choix = 0;
    });
    _attente?.cancel();
    // Le serveur n'est interrogé qu'une fois la frappe posée.
    _attente = Timer(const Duration(milliseconds: 250), () {
      if (mounted) setState(() => _recherche = texte.trim());
    });
  }

  List<_Resultat> _pages() {
    final cle = _sansAccents(_texte.trim());
    return [
      for (final d in widget.domaines)
        for (final p in d.pages)
          if (cle.isEmpty || _sansAccents('${d.libelle} ${p.libelle} ${p.description}').contains(cle))
            _Resultat(d.icone, p.libelle, d.libelle, p.chemin),
    ];
  }

  void _ouvrir(_Resultat r) {
    Navigator.of(context).pop();
    GoRouter.of(widget.parent).go(r.chemin);
  }

  Widget _feuille(BuildContext context, List<_Resultat> resultats, {required bool chargement}) => Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16),
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const TitreFeuille('Rechercher'),
          TextField(
            key: const Key('recherche-globale-saisie'),
            controller: _saisie,
            autofocus: true,
            textInputAction: TextInputAction.search,
            onChanged: _changer,
            onSubmitted: (_) {
              if (resultats.isNotEmpty) _ouvrir(resultats.first);
            },
            decoration: decorationChampPremium(
              context,
              hint: 'Chauffeur, numéro, page…',
              icone: Icons.search_rounded,
              suffixe: chargement
                  ? const Padding(
                      padding: EdgeInsets.all(14),
                      child: SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2)),
                    )
                  : null,
            ).copyWith(fillColor: Theme.of(context).colorScheme.surfaceContainerLowest),
          ),
          const SizedBox(height: 12),
          Flexible(
            child: SingleChildScrollView(
              padding: const EdgeInsets.only(bottom: 20),
              child: resultats.isEmpty
                  ? EtatVide(icone: Icons.search_off_rounded, texte: 'Aucun résultat pour « $_texte ».')
                  : CarteListe(children: [
                      for (final r in resultats)
                        LignePremium(
                          icone: r.icone,
                          titre: r.titre,
                          sousTitre: r.sousTitre,
                          trailing: const Icon(Icons.chevron_right_rounded),
                          onTap: () => _ouvrir(r),
                        ),
                    ]),
            ),
          ),
        ]),
      );

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final chauffeurs = _recherche.length >= 2 ? ref.watch(rechercheChauffeursProvider(_recherche)) : null;
    final resultats = [
      ...?chauffeurs?.valueOrNull?.take(6).map((FicheChauffeur c) => _Resultat(Icons.person_outline_rounded,
          c.nomComplet.isEmpty ? (c.telephone ?? 'Chauffeur') : c.nomComplet, c.telephone ?? 'Chauffeur',
          '/gestion/chauffeurs/${c.id}')),
      ..._pages(),
    ];
    final choix = resultats.isEmpty ? -1 : _choix.clamp(0, resultats.length - 1);

    if (widget.enBas) return _feuille(context, resultats, chargement: chauffeurs?.isLoading ?? false);

    return Align(
      alignment: const Alignment(0, -0.55),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 560, maxHeight: 480),
        child: Material(
          color: scheme.surface,
          clipBehavior: Clip.antiAlias,
          shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(16), side: BorderSide(color: scheme.outlineVariant)),
          child: CallbackShortcuts(
            bindings: {
              const SingleActivator(LogicalKeyboardKey.arrowDown): () =>
                  setState(() => _choix = (choix + 1).clamp(0, resultats.length - 1)),
              const SingleActivator(LogicalKeyboardKey.arrowUp): () =>
                  setState(() => _choix = (choix - 1).clamp(0, resultats.length - 1)),
            },
            child: Column(mainAxisSize: MainAxisSize.min, children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 10, 10, 10),
                child: Row(children: [
                  Icon(Icons.search_rounded, color: scheme.onSurfaceVariant),
                  const SizedBox(width: 10),
                  Expanded(
                    child: TextField(
                      key: const Key('recherche-globale-saisie'),
                      controller: _saisie,
                      autofocus: true,
                      onChanged: _changer,
                      onSubmitted: (_) {
                        if (choix >= 0) _ouvrir(resultats[choix]);
                      },
                      style: theme.textTheme.titleMedium,
                      decoration: const InputDecoration(
                        hintText: 'Chauffeur, numéro, page…',
                        filled: false,
                        border: InputBorder.none,
                        enabledBorder: InputBorder.none,
                        focusedBorder: InputBorder.none,
                      ),
                    ),
                  ),
                  if (chauffeurs?.isLoading ?? false)
                    const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2)),
                ]),
              ),
              const Divider(),
              Flexible(
                child: resultats.isEmpty
                    ? Padding(
                        padding: const EdgeInsets.all(28),
                        child: Text('Aucun résultat pour « $_texte ».',
                            style: TextStyle(color: scheme.onSurfaceVariant)),
                      )
                    : ListView.builder(
                        shrinkWrap: true,
                        padding: const EdgeInsets.all(6),
                        itemCount: resultats.length,
                        itemBuilder: (_, i) {
                          final r = resultats[i];
                          return ListTile(
                            dense: true,
                            selected: i == choix,
                            selectedTileColor: scheme.surfaceContainerHigh,
                            selectedColor: scheme.onSurface,
                            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                            leading: Icon(r.icone, size: 20),
                            title: Text(r.titre, style: const TextStyle(fontWeight: FontWeight.w600)),
                            subtitle: Text(r.sousTitre),
                            trailing: i == choix ? const Icon(Icons.keyboard_return_rounded, size: 16) : null,
                            onTap: () => _ouvrir(r),
                          );
                        },
                      ),
              ),
              Container(
                width: double.infinity,
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                decoration: BoxDecoration(border: Border(top: BorderSide(color: scheme.outlineVariant))),
                child: Text('↑ ↓ pour choisir · Entrée pour ouvrir · Échap pour fermer',
                    style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
              ),
            ]),
          ),
        ),
      ),
    );
  }
}
