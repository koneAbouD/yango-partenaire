import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/etat_yango_pro.dart';
import '../../domain/repositories/yango_pro_repository.dart';
import '../providers/reparation_yango_providers.dart';
import '../widgets/gestes_reparation.dart';
import '../widgets/guide_visuel.dart';
import '../widgets/telephone.dart';

/// Du geste le moins risqué au plus lourd ; on ne passe au suivant que si Yango Pro ne marche toujours pas.
enum _Etape { cache, donnees, reinstallation }

/// Réparation guidée de Yango Pro (ADR 0038) : le téléphone interdit d'effacer les données d'une autre application,
/// on ouvre donc ses réglages au bon endroit et on montre, écran par écran, où appuyer.
class ReparationYangoPage extends ConsumerStatefulWidget {
  const ReparationYangoPage({super.key});

  @override
  ConsumerState<ReparationYangoPage> createState() => _ReparationYangoPageState();
}

class _ReparationYangoPageState extends ConsumerState<ReparationYangoPage> {
  /// iPhone : pas de cache à vider, seule la réinstallation existe.
  static bool get _iphone => defaultTargetPlatform == TargetPlatform.iOS;

  final _defilement = ScrollController();
  late _Etape _etape = _iphone ? _Etape.reinstallation : _Etape.cache;

  /// Choix du chauffeur quand les écrans montrés ne ressemblent pas à son téléphone.
  ModeleReglages? _modeleChoisi;

  /// Les réglages (ou le magasin) ont été ouverts : on demande maintenant si Yango Pro remarche.
  bool _fait = false;
  bool _numeroConfirme = false;

  /// Arrivé par le bouton : le guide reprend à l'écran que le chauffeur a sous les yeux.
  bool _parRaccourci = false;

  YangoProRepository get _yango => ref.read(yangoProRepositoryProvider);

  @override
  void dispose() {
    _defilement.dispose();
    super.dispose();
  }

  Future<void> _agir() async {
    final ok = await executer(
        context, () => (_etape == _Etape.reinstallation ? _yango.ouvrirMagasin() : _yango.ouvrirReglages()).ouEchec());
    if (!ok || !mounted) return;
    setState(() {
      _fait = true;
      _parRaccourci = true;
    });
  }

  void _continuer() {
    setState(() {
      _etape = _Etape.values[_etape.index + 1];
      _fait = false;
      _parRaccourci = false;
      _numeroConfirme = false;
    });
    if (_defilement.hasClients) _defilement.jumpTo(0);
  }

  @override
  Widget build(BuildContext context) {
    final etat = ref.watch(etatYangoProProvider);
    final present = _iphone || (etat.valueOrNull?.installe ?? false);
    return Scaffold(
      appBar: const AppHeader(title: 'Réparer Yango Pro'),
      bottomNavigationBar: etat.hasValue && present ? _actions(context, etat.requireValue) : null,
      body: Asynchrone(
        valeur: etat,
        reessayer: () => ref.invalidate(etatYangoProProvider),
        donnees: (etat) => present
            ? LayoutBuilder(builder: (context, place) => _guide(context, etat, place))
            : ListView(padding: const EdgeInsets.fromLTRB(16, 4, 16, 24), children: _absente(context)),
      ),
    );
  }

  List<Widget> _absente(BuildContext context) => [
        const EtatVide(icone: Icons.search_off_rounded, texte: 'Yango Pro n\'est pas installée sur ce téléphone.'),
        const SizedBox(height: 20),
        FilledButton(
          key: const Key('bouton-installer-yango'),
          onPressed: () async {
            await executer(context, () => _yango.ouvrirMagasin().ouEchec());
            ref.invalidate(etatYangoProProvider);
          },
          style: styleBoutonPrincipal(),
          child: contenuBouton(context, 'Installer Yango Pro', icone: Icons.download_rounded),
        ),
      ];

  List<Geste> _gestes(ModeleReglages modele) => switch (_etape) {
        _Etape.cache => gestesCache(modele),
        _Etape.donnees => gestesDonnees(modele),
        _Etape.reinstallation => _iphone ? gestesIphone : gestesGooglePlay,
      };

  Widget _guide(BuildContext context, EtatYangoPro etat, BoxConstraints place) {
    final modele = _modeleChoisi ?? etat.modele;
    final gestes = _gestes(modele);
    final raccourci = _parRaccourci ? gestes.indexWhere((g) => g.raccourci) : 0;
    final depart = raccourci < 0 ? 0 : raccourci;
    // Le téléphone entier tient à l'écran quand c'est possible, sans jamais devenir illisible.
    final parLargeur = (place.maxWidth - 32) / Telephone.largeurPour(1);
    final hauteur = (place.maxHeight - 250).clamp(400.0, 620.0).clamp(0.0, parLargeur).toDouble();
    return ListView(
      controller: _defilement,
      padding: const EdgeInsets.fromLTRB(16, 4, 16, 20),
      children: [
        _EnTete(etape: _etape, seule: _iphone),
        const SizedBox(height: 18),
        IconeYango(
          image: etat.icone == null ? null : MemoryImage(etat.icone!),
          child: GuideVisuel(
              key: ValueKey((_etape, modele, depart)), gestes: gestes, hauteur: hauteur, depart: depart),
        ),
        if (_etape != _Etape.reinstallation) ...[
          const SizedBox(height: 18),
          Text('Votre téléphone est différent ?',
              textAlign: TextAlign.center,
              style: Theme.of(context)
                  .textTheme
                  .bodySmall
                  ?.copyWith(color: Theme.of(context).colorScheme.onSurfaceVariant)),
          const SizedBox(height: 8),
          Center(
            child: SegmentedButton<ModeleReglages>(
              key: const Key('choix-modele'),
              showSelectedIcon: false,
              segments: const [
                ButtonSegment(value: ModeleReglages.samsung, label: Text('Samsung')),
                ButtonSegment(value: ModeleReglages.android, label: Text('Autre Android')),
              ],
              selected: {modele},
              onSelectionChanged: (choix) => setState(() => _modeleChoisi = choix.first),
            ),
          ),
        ],
      ],
    );
  }

  /// Toujours sous le pouce : ouvrir les réglages, puis dire si Yango Pro remarche.
  Widget _actions(BuildContext context, EtatYangoPro etat) {
    final raccourci = _gestes(_modeleChoisi ?? etat.modele).indexWhere((g) => g.raccourci);
    final scheme = Theme.of(context).colorScheme;
    final risque = _etape != _Etape.cache;
    final libelle = switch (_etape) {
      _Etape.reinstallation => _iphone ? 'Ouvrir l\'App Store' : 'Ouvrir Google Play',
      _ => 'Ouvrir les réglages de Yango Pro',
    };
    return DecoratedBox(
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        border: Border(top: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5))),
        boxShadow: const [BoxShadow(color: Color(0x14000000), blurRadius: 18, offset: Offset(0, -4))],
      ),
      child: SafeArea(
        top: false,
        child: ConstrainedBox(
          // Petit écran et grands caractères : la barre défile plutôt que de cacher le guide.
          constraints: BoxConstraints(maxHeight: MediaQuery.sizeOf(context).height * 0.5),
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: _fait
                  ? _verdict(context, libelle)
                  : [
                      if (risque) ...[_confirmationNumero(), const SizedBox(height: 10)],
                      FilledButton(
                        key: const Key('bouton-agir'),
                        onPressed: risque && !_numeroConfirme ? null : _agir,
                        style: styleBoutonPrincipal(),
                        child: contenuBouton(context, libelle, icone: Icons.open_in_new_rounded),
                      ),
                      // Les réglages s'atteignent aussi à la main, sans passer par le bouton.
                      if (raccourci >= 0) ...[
                        const SizedBox(height: 8),
                        Text('Raccourci : ce bouton ouvre directement l\'image ${raccourci + 1}.',
                            textAlign: TextAlign.center,
                            style: Theme.of(context).textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                        TextButton(
                          key: const Key('bouton-fait'),
                          onPressed: risque && !_numeroConfirme ? null : () => setState(() => _fait = true),
                          child: const Text('C\'est fait'),
                        ),
                      ],
                    ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _confirmationNumero() {
    final telephone = ref.watch(sessionProvider).valueOrNull?.telephone;
    return CheckboxListTile(
      key: const Key('numero-yango-confirme'),
      value: _numeroConfirme,
      onChanged: (v) => setState(() => _numeroConfirme = v ?? false),
      controlAffinity: ListTileControlAffinity.leading,
      contentPadding: EdgeInsets.zero,
      dense: true,
      title: const Text('J\'ai accès à mon numéro Yango',
          style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w700)),
      // Espaces insécables : le numéro reste entier sur sa ligne.
      subtitle: Text('Yango peut envoyer un code'
          '${telephone == null ? '' : ' au ${telephoneAffiche(telephone).replaceAll(' ', '\u00A0')}'} pour vous '
          'reconnecter. Sans ce numéro, appelez votre gestionnaire.'),
    );
  }

  List<Widget> _verdict(BuildContext context, String libelle) {
    final theme = Theme.of(context);
    final derniere = _etape == _Etape.reinstallation;
    return [
      Text('Yango Pro fonctionne maintenant ?',
          textAlign: TextAlign.center, style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
      const SizedBox(height: 10),
      FilledButton(
        key: const Key('bouton-ouvrir-yango'),
        onPressed: () => executer(context, () => _yango.ouvrir().ouEchec()),
        style: styleBoutonPrincipal(hauteur: 52),
        child: contenuBouton(context, 'Essayer Yango Pro', icone: Icons.play_arrow_rounded),
      ),
      const SizedBox(height: 8),
      if (derniere)
        Text('Le problème continue ? Appelez votre gestionnaire et dites-lui le message affiché par Yango Pro.',
            textAlign: TextAlign.center, style: theme.textTheme.bodySmall?.copyWith(height: 1.35))
      else
        OutlinedButton(
          key: const Key('bouton-toujours-bloque'),
          onPressed: _continuer,
          style: OutlinedButton.styleFrom(
            minimumSize: const Size.fromHeight(48),
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonChampPremium)),
          ),
          child: const Text('Non, le problème continue'),
        ),
      TextButton(key: const Key('bouton-rouvrir'), onPressed: _agir, child: Text(libelle)),
    ];
  }
}

/// Où l'on en est : trois jalons, le nom de l'étape et ce qu'elle entraîne.
class _EnTete extends StatelessWidget {
  const _EnTete({required this.etape, required this.seule});

  final _Etape etape;

  /// iPhone : une seule étape, pas de jalons.
  final bool seule;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final (titre, detail) = switch (etape) {
      _Etape.cache => ('Vider le cache', 'Sans danger : vous restez normalement connecté.'),
      _Etape.donnees => ('Effacer les données', 'Yango Pro repart à zéro : vous devrez vous reconnecter.'),
      _Etape.reinstallation => ('Réinstaller Yango Pro', 'Yango Pro repart à zéro : vous devrez vous reconnecter.'),
    };
    final risque = etape != _Etape.cache;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      if (!seule) ...[
        Semantics(
          label: 'Étape ${etape.index + 1} sur ${_Etape.values.length}',
          child: Row(children: [
            for (final e in _Etape.values) ...[
              if (e.index > 0) const SizedBox(width: 6),
              Expanded(
                child: Container(
                  height: 6,
                  decoration: BoxDecoration(
                    color: e.index <= etape.index ? scheme.primary : scheme.surfaceContainerHighest,
                    borderRadius: BorderRadius.circular(3),
                  ),
                ),
              ),
            ],
          ]),
        ),
        const SizedBox(height: 12),
      ],
      Text(titre,
          key: const Key('etape-reparation'),
          style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.4)),
      const SizedBox(height: 4),
      Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(risque ? Icons.warning_amber_rounded : Icons.verified_user_outlined,
            size: 18, color: risque ? Colors.orange.shade900 : Colors.green.shade700),
        const SizedBox(width: 6),
        Expanded(
          child: Text('$detail Terminez d\'abord votre course.',
              style: theme.textTheme.bodyMedium?.copyWith(height: 1.35, color: scheme.onSurfaceVariant)),
        ),
      ]),
    ]);
  }
}
