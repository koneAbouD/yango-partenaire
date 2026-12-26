import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';

import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../../core/widgets/zone_barre_systeme.dart';

/// Logiciels libres utilisés par l'application : une ligne par logiciel, avec recherche ; toucher une ligne ouvre le
/// texte complet de ses licences. Remplace la page standard de Flutter (`showLicensePage`), même source.
class LicencesPage extends StatefulWidget {
  const LicencesPage({super.key});

  static Future<void> ouvrir(BuildContext context) => Navigator.of(context).push<void>(
      MaterialPageRoute(builder: (_) => const ZoneBarreSysteme(child: LicencesPage())));

  @override
  State<LicencesPage> createState() => _LicencesPageState();
}

class _LicencesPageState extends State<LicencesPage> {
  late Future<List<_Logiciel>> _chargement = _charger();
  final _saisie = TextEditingController();
  String _recherche = '';

  @override
  void dispose() {
    _saisie.dispose();
    super.dispose();
  }

  static Future<List<_Logiciel>> _charger() async {
    final parNom = <String, List<LicenseEntry>>{};
    await for (final licence in LicenseRegistry.licenses) {
      for (final nom in licence.packages) {
        (parNom[nom] ??= []).add(licence);
      }
    }
    return [for (final e in parNom.entries) _Logiciel(e.key, e.value)]
      ..sort((a, b) => a.nom.toLowerCase().compareTo(b.nom.toLowerCase()));
  }

  void _chercher(String texte) => setState(() => _recherche = texte.trim().toLowerCase());

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: const AppHeader(title: 'Licences'),
        body: FutureBuilder<List<_Logiciel>>(
          future: _chargement,
          builder: (context, etat) {
            if (etat.hasError) {
              return Center(
                child: Column(mainAxisSize: MainAxisSize.min, children: [
                  const Text('Les licences n\'ont pas pu être lues.'),
                  TextButton(
                    onPressed: () => setState(() => _chargement = _charger()),
                    child: const Text('Réessayer'),
                  ),
                ]),
              );
            }
            final tous = etat.data;
            if (tous == null) return const Center(child: CircularProgressIndicator());
            return _liste(context, tous);
          },
        ),
      );

  Widget _liste(BuildContext context, List<_Logiciel> tous) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final visibles = [
      for (final l in tous)
        if (l.nom.toLowerCase().contains(_recherche)) l,
    ];
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 14),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Text(
            'L\'application utilise ${tous.length} logiciels libres. Touchez un nom pour lire sa licence.',
            style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
          ),
          const SizedBox(height: 12),
          TextField(
            key: const Key('recherche-licence'),
            controller: _saisie,
            onChanged: _chercher,
            textInputAction: TextInputAction.search,
            decoration: decorationChampPremium(
              context,
              hint: 'Rechercher un logiciel',
              icone: Icons.search_rounded,
              suffixe: _recherche.isEmpty
                  ? null
                  : IconButton(
                      tooltip: 'Effacer',
                      icon: const Icon(Icons.close_rounded),
                      onPressed: () {
                        _saisie.clear();
                        _chercher('');
                      },
                    ),
            ).copyWith(fillColor: scheme.surfaceContainerLowest),
          ),
        ]),
      ),
      Expanded(
        child: visibles.isEmpty
            ? const Padding(
                padding: EdgeInsets.symmetric(horizontal: 16),
                child: Align(
                  alignment: Alignment.topCenter,
                  child: EtatVide(icone: Icons.search_off_rounded, texte: 'Aucun logiciel de ce nom.'),
                ),
              )
            // Une carte par ligne, construite au défilement : la liste reste fluide.
            : ListView.separated(
                padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
                keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
                itemCount: visibles.length,
                separatorBuilder: (_, _) => const SizedBox(height: 8),
                itemBuilder: (context, i) {
                  final l = visibles[i];
                  return CartePremium(
                    key: Key('licence-${l.nom}'),
                    padding: EdgeInsets.zero,
                    onTap: () => Navigator.of(context).push<void>(MaterialPageRoute(
                        builder: (_) => ZoneBarreSysteme(child: _TexteLicencesPage(logiciel: l)))),
                    child: LignePremium(
                      icone: Icons.description_outlined,
                      titre: l.nom,
                      sousTitre: l.resume,
                      trailing: Icon(Icons.chevron_right_rounded, color: scheme.onSurfaceVariant),
                    ),
                  );
                },
              ),
      ),
    ]);
  }
}

class _Logiciel {
  _Logiciel(this.nom, this.licences);

  final String nom;
  final List<LicenseEntry> licences;

  /// « Licence MIT », « 3 licences · MIT, BSD »…
  late final String resume = () {
    final types = {for (final l in licences) ?_type(l)}.join(', ');
    if (licences.length == 1) return types.isEmpty ? '1 licence' : 'Licence $types';
    return types.isEmpty ? '${licences.length} licences' : '${licences.length} licences · $types';
  }();

  /// Famille de licence, reconnue à ses premiers paragraphes ; `null` si elle n'est pas courante.
  static String? _type(LicenseEntry licence) {
    final debut = licence.paragraphs.take(6).map((p) => p.text).join(' ').toLowerCase();
    if (debut.contains('apache license')) return 'Apache 2.0';
    if (debut.contains('mozilla public license')) return 'MPL';
    if (debut.contains('sil open font license')) return 'OFL';
    if (debut.contains('permission is hereby granted, free of charge')) return 'MIT';
    if (debut.contains('redistribution and use in source and binary forms')) return 'BSD';
    return null;
  }
}

/// Texte complet des licences d'un logiciel, une carte par licence. Le texte d'origine (en anglais) fait foi : il n'est
/// ni traduit ni abrégé.
class _TexteLicencesPage extends StatelessWidget {
  const _TexteLicencesPage({required this.logiciel});

  final _Logiciel logiciel;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final licences = logiciel.licences;
    return Scaffold(
      appBar: AppHeader(title: logiciel.nom),
      body: SelectionArea(
        child: ListView.separated(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          itemCount: licences.length,
          separatorBuilder: (_, _) => const SizedBox(height: 12),
          itemBuilder: (context, i) => CartePremium(
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              if (licences.length > 1) TitreSection('Licence ${i + 1} sur ${licences.length}'),
              for (final p in licences[i].paragraphs)
                Padding(
                  padding: EdgeInsets.only(
                      bottom: 10, left: p.indent == LicenseParagraph.centeredIndent ? 0 : 12.0 * p.indent),
                  child: Text(
                    p.text,
                    textAlign: p.indent == LicenseParagraph.centeredIndent ? TextAlign.center : TextAlign.start,
                    style: theme.textTheme.bodySmall?.copyWith(
                      fontSize: 13,
                      height: 1.5,
                      fontWeight: p.indent == LicenseParagraph.centeredIndent ? FontWeight.w700 : null,
                    ),
                  ),
                ),
            ]),
          ),
        ),
      ),
    );
  }
}
