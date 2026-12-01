import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/page_formulaire.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../chauffeur/domain/entities/modification_chauffeur.dart';
import '../../../chauffeur/presentation/widgets/champs_vehicule.dart';
import '../../../chauffeur/presentation/pages/modification_chauffeur_page.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/entities/profil_chauffeur.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';

/// Transition vers le profil : la page glisse légèrement depuis la droite en fondu (300 ms), l'avatar du chauffeur
/// passe de la carte à l'en-tête (Hero). Plus douce que le zoom par défaut, qui faisait « sauter » l'écran.
CustomTransitionPage<void> transitionProfil(GoRouterState etat, Widget page) => CustomTransitionPage<void>(
      key: etat.pageKey,
      child: page,
      transitionDuration: const Duration(milliseconds: 300),
      reverseTransitionDuration: const Duration(milliseconds: 240),
      transitionsBuilder: (_, animation, secondaire, enfant) {
        final courbe = CurvedAnimation(parent: animation, curve: Curves.easeOutCubic, reverseCurve: Curves.easeInCubic);
        return FadeTransition(
          opacity: courbe,
          child: SlideTransition(
            position: Tween(begin: const Offset(0.08, 0), end: Offset.zero).animate(courbe),
            child: enfant,
          ),
        );
      },
    );

/// Profil d'un chauffeur inscrit par le prospecteur (ADR 0024) : dossier, niveau, véhicule ; affecter un véhicule
/// du parc par sa plaque ou ajouter un nouveau véhicule, une fois le profil créé chez Yango.
///
/// [apercu] : l'inscription déjà connue de la liste ; l'en-tête s'affiche aussitôt, la suite apparaît en fondu.
class ProfilChauffeurPage extends ConsumerWidget {
  const ProfilChauffeurPage({super.key, required this.inscriptionId, this.apercu});

  final String inscriptionId;
  final Inscription? apercu;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final profil = ref.watch(profilChauffeurProvider(inscriptionId));
    void rafraichir() {
      ref.invalidate(profilChauffeurProvider(inscriptionId));
      ref.invalidate(mesGainsProvider);
    }

    final charge = profil.valueOrNull;
    final enTete = charge ?? (apercu == null ? null : ProfilChauffeur(inscription: apercu!, profilCree: false));
    final Widget corps;
    if (profil.hasError && charge == null) {
      corps = MessageErreur(
        key: const ValueKey('erreur'),
        erreur: profil.error!,
        reessayer: () => ref.invalidate(profilChauffeurProvider(inscriptionId)),
      );
    } else if (charge == null) {
      corps = enTete == null
          ? const Padding(
              key: ValueKey('chargement'),
              padding: EdgeInsets.all(32),
              child: Center(child: CircularProgressIndicator()),
            )
          : const _Squelette(key: ValueKey('squelette'));
    } else {
      corps = _Details(
        key: const ValueKey('details'),
        profil: charge,
        affecter: () async {
          if (await _affecter(context, ref, charge)) rafraichir();
        },
        ajouter: () async {
          if (await _ajouter(context, ref, charge)) rafraichir();
        },
        modifier: () async {
          if (await _modifier(context, ref, charge)) rafraichir();
        },
      );
    }

    return Scaffold(
      appBar: const AppHeader(title: 'Chauffeur'),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(profilChauffeurProvider(inscriptionId).future),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 28),
          children: [
            if (enTete != null) ...[
              AnimatedSize(
                duration: const Duration(milliseconds: 220),
                curve: Curves.easeOutCubic,
                alignment: Alignment.topCenter,
                child: _EnTete(profil: enTete),
              ),
              const SizedBox(height: 22),
            ],
            AnimatedSwitcher(
              duration: const Duration(milliseconds: 260),
              switchInCurve: Curves.easeOutCubic,
              switchOutCurve: Curves.easeInCubic,
              layoutBuilder: (actuel, precedents) => Stack(
                alignment: Alignment.topCenter,
                children: [...precedents, ?actuel],
              ),
              transitionBuilder: (enfant, animation) => FadeTransition(
                opacity: animation,
                child: SlideTransition(
                  position: Tween(begin: const Offset(0, 0.03), end: Offset.zero).animate(animation),
                  child: enfant,
                ),
              ),
              child: corps,
            ),
          ],
        ),
      ),
    );
  }

  /// Correction de l'identité, possible quelques minutes après l'envoi du dossier (ADR 0026).
  Future<bool> _modifier(BuildContext context, WidgetRef ref, ProfilChauffeur p) {
    final i = p.inscription;
    return modifierChauffeur(
      context,
      actuelle: IdentiteModifiable(
        prenom: i.prenom,
        nom: i.nom,
        telephoneMasque: i.telephoneMasque,
        permisDelivreLe: i.permisDelivreLe,
        permisExpireLe: i.permisExpireLe,
        dateNaissance: i.dateNaissance,
      ),
      enregistrer: (m) => ref.read(prospectionRepositoryProvider).modifierChauffeur(inscriptionId, m),
      note: '${_fenetre(p)} Ensuite, seule la gestion peut corriger le chauffeur.',
    );
  }

  Future<bool> _affecter(BuildContext context, WidgetRef ref, ProfilChauffeur p) async {
    final ok = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (_) => _Affectation(inscriptionId: inscriptionId, nom: p.inscription.nomComplet),
    );
    if (ok != true || !context.mounted) return false;
    ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Véhicule affecté au chauffeur')));
    return true;
  }

  Future<bool> _ajouter(BuildContext context, WidgetRef ref, ProfilChauffeur p) async {
    // `true` : demande envoyée à la gestion ; `false` : ajouté directement ; `null` : abandon.
    final enAttente = await ouvrirPageFormulaire<bool>(
      context,
      (_) => _NouveauVehicule(inscriptionId: inscriptionId, nom: p.inscription.nomComplet),
    );
    if (enAttente == null || !context.mounted) return false;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(enAttente
            ? 'Demande envoyée : la gestion valide l\'ajout du véhicule'
            : 'Véhicule ajouté au parc Yango et lié au chauffeur')));
    return true;
  }
}

/// Véhicule, demande en cours et actions, une fois le profil chargé.
class _Details extends StatelessWidget {
  const _Details({
    super.key,
    required this.profil,
    required this.affecter,
    required this.ajouter,
    required this.modifier,
  });

  final ProfilChauffeur profil;
  final VoidCallback affecter;
  final VoidCallback ajouter;
  final VoidCallback modifier;

  @override
  Widget build(BuildContext context) {
    final p = profil;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (p.modifiable) ...[
          OutlinedButton.icon(
            key: const Key('bouton-modifier-chauffeur'),
            onPressed: modifier,
            style: OutlinedButton.styleFrom(
              minimumSize: const Size.fromHeight(52),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonChampPremium)),
            ),
            icon: const Icon(Icons.edit_rounded),
            label: const Text('Corriger les informations'),
          ),
          const SizedBox(height: 8),
          _Rappel(_fenetre(p)),
          const SizedBox(height: 22),
        ],
        const TitreSection('Véhicule'),
        _CarteVehicule(profil: p),
        if (p.demande != null && (p.demande!.enAttente || p.demande!.statut == 'REFUSEE')) ...[
          const SizedBox(height: 10),
          _CarteDemande(demande: p.demande!),
        ],
        const SizedBox(height: 14),
        if (p.profilCree) ...[
          FilledButton.icon(
            key: const Key('bouton-affecter-vehicule'),
            onPressed: affecter,
            style: styleBoutonPrincipal(),
            icon: const Icon(Icons.pin_outlined),
            label: Text(p.vehicule == null ? 'Affecter un véhicule du parc' : 'Changer pour un véhicule du parc'),
          ),
          const SizedBox(height: 10),
          OutlinedButton.icon(
            key: const Key('bouton-nouveau-vehicule-prospecteur'),
            onPressed: ajouter,
            style: OutlinedButton.styleFrom(
              minimumSize: const Size.fromHeight(52),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonChampPremium)),
            ),
            icon: const Icon(Icons.add_rounded),
            label: const Text('Ajouter un nouveau véhicule'),
          ),
          const SizedBox(height: 12),
          const _Rappel('Le chauffeur est prévenu par notification de tout changement de véhicule.'),
        ] else
          _Rappel(
            p.inscription.statut == StatutInscription.rejetee || p.inscription.statut == StatutInscription.rejeteeDoublon
                ? 'Ce dossier a été rejeté : aucun véhicule ne peut lui être affecté.'
                : 'Le véhicule se gère une fois le profil du chauffeur créé chez Yango, après validation du dossier.',
          ),
      ],
    );
  }
}

/// Emplacements de la section véhicule pendant le chargement, qui pulsent doucement (pas de roue qui tourne).
class _Squelette extends StatefulWidget {
  const _Squelette({super.key});

  @override
  State<_Squelette> createState() => _SqueletteState();
}

class _SqueletteState extends State<_Squelette> with SingleTickerProviderStateMixin {
  late final _pulsation =
      AnimationController(vsync: this, duration: const Duration(milliseconds: 900))..repeat(reverse: true);

  @override
  void dispose() {
    _pulsation.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    Widget bloc(double hauteur, {double? largeur, double rayon = 14}) => Container(
          height: hauteur,
          width: largeur,
          decoration: BoxDecoration(color: scheme.surfaceContainerHigh, borderRadius: BorderRadius.circular(rayon)),
        );
    return FadeTransition(
      opacity: Tween(begin: 0.45, end: 1.0).animate(CurvedAnimation(parent: _pulsation, curve: Curves.easeInOut)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Align(alignment: Alignment.centerLeft, child: bloc(16, largeur: 90, rayon: 6)),
          const SizedBox(height: 12),
          bloc(80, rayon: 20),
          const SizedBox(height: 14),
          bloc(52, rayon: rayonChampPremium),
          const SizedBox(height: 10),
          bloc(52, rayon: rayonChampPremium),
        ],
      ),
    );
  }
}

class _EnTete extends StatelessWidget {
  const _EnTete({required this.profil});

  final ProfilChauffeur profil;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final i = profil.inscription;
    final nom = i.nomComplet;
    return CarteVedette(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Hero(
                tag: 'avatar-chauffeur-${i.id}',
                child: CircleAvatar(
                  radius: 26,
                  backgroundColor: scheme.surfaceContainerLowest,
                  child: Text(
                    nom.isEmpty ? '?' : nom.characters.first.toUpperCase(),
                    style: TextStyle(fontWeight: FontWeight.w900, fontSize: 20, color: scheme.onPrimaryContainer),
                  ),
                ),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      nom,
                      style: theme.textTheme.titleLarge?.copyWith(
                        fontWeight: FontWeight.w900,
                        color: scheme.onPrimaryContainer,
                      ),
                    ),
                    Text(i.telephoneMasque, style: TextStyle(color: scheme.onPrimaryContainer)),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              PastilleInscription(i.statut),
              if (profil.niveau != null)
                PastilleStatutPremium(texte: 'Niveau ${niveau(profil.niveau!)}', couleur: Colors.amber),
              if (profil.workStatusYango == 'working')
                const PastilleStatutPremium(texte: 'Actif chez Yango', couleur: Colors.green),
            ],
          ),
          const SizedBox(height: 8),
          Text(
            'Inscrit le ${date(i.soumiseLe)}',
            style: theme.textTheme.bodySmall?.copyWith(color: scheme.onPrimaryContainer),
          ),
          if (i.motif != null)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text('Motif : ${i.motif}', style: theme.textTheme.bodySmall?.copyWith(color: scheme.error)),
            ),
        ],
      ),
    );
  }
}

class _CarteVehicule extends StatelessWidget {
  const _CarteVehicule({required this.profil});

  final ProfilChauffeur profil;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final v = profil.vehicule;
    return CartePremium(
      key: const Key('carte-vehicule-chauffeur'),
      child: Row(
        children: [
          PastilleIcone(Icons.directions_car_rounded, taille: 48, attenue: v == null),
          const SizedBox(width: 14),
          Expanded(
            child: v == null
                ? Text(
                    'Aucun véhicule lié',
                    style: theme.textTheme.titleSmall?.copyWith(color: scheme.onSurfaceVariant),
                  )
                : Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        v.libelle.isEmpty ? 'Véhicule' : v.libelle,
                        style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800),
                      ),
                      const SizedBox(height: 6),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                        decoration: BoxDecoration(
                          color: scheme.surfaceContainerLowest,
                          borderRadius: BorderRadius.circular(8),
                          border: Border.all(color: scheme.onSurface, width: 1.4),
                        ),
                        child: Text(
                          v.immatriculation,
                          style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1.5),
                        ),
                      ),
                    ],
                  ),
          ),
        ],
      ),
    );
  }
}

/// Demande de nouveau véhicule en attente de la gestion, ou refusée avec son motif (ADR 0025).
class _CarteDemande extends StatelessWidget {
  const _CarteDemande({required this.demande});

  final DemandeVehicule demande;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final refusee = demande.statut == 'REFUSEE';
    return Container(
      key: const Key('carte-demande-vehicule'),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: refusee ? scheme.errorContainer : scheme.primaryContainer.withValues(alpha: 0.45),
        borderRadius: BorderRadius.circular(16),
      ),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(refusee ? Icons.block_rounded : Icons.hourglass_top_rounded,
            color: refusee ? scheme.onErrorContainer : scheme.onPrimaryContainer),
        const SizedBox(width: 12),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(refusee ? 'Demande refusée' : 'Demande en attente de la gestion',
                style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
            const SizedBox(height: 2),
            Text('${demande.libelle} · ${demande.immatriculation}', style: theme.textTheme.bodyMedium),
            if (refusee && demande.motif != null) Text('Motif : ${demande.motif}', style: theme.textTheme.bodySmall),
          ]),
        ),
      ]),
    );
  }
}

class _Rappel extends StatelessWidget {
  const _Rappel(this.texte);

  final String texte;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(Icons.info_outline_rounded, size: 18, color: scheme.onSurfaceVariant),
        const SizedBox(width: 8),
        Expanded(
          child: Text(
            texte,
            style: Theme.of(context).textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
          ),
        ),
      ],
    );
  }
}

/// Affecter un véhicule du parc par sa plaque (ponctuation indifférente).
class _Affectation extends ConsumerStatefulWidget {
  const _Affectation({required this.inscriptionId, required this.nom});

  final String inscriptionId;
  final String nom;

  @override
  ConsumerState<_Affectation> createState() => _AffectationState();
}

class _AffectationState extends ConsumerState<_Affectation> {
  final _plaque = TextEditingController();
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    _plaque.dispose();
    super.dispose();
  }

  Future<void> _valider() async {
    final invalide = Saisies.validerPlaque(_plaque.text);
    if (invalide != null) {
      setState(() => _erreur = invalide);
      return;
    }
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    try {
      await ref
          .read(prospectionRepositoryProvider)
          .affecterVehicule(widget.inscriptionId, Saisies.normaliserPlaque(_plaque.text))
          .ouEchec();
      if (mounted) Navigator.pop(context, true);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreur = f.message;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return DialogueGestion(
      icone: Icons.pin_outlined,
      titre: 'Affecter un véhicule',
      sousTitre: 'Pour ${widget.nom}',
      largeur: 440,
      actions: [
        TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
        BoutonDialogue(
          key: const Key('bouton-confirmer-affectation'),
          libelle: 'Affecter',
          icone: Icons.check_rounded,
          occupe: _envoi,
          onPressed: _valider,
        ),
      ],
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            'Saisissez la plaque d\'un véhicule déjà dans le parc Yango, avec ou sans tirets.',
            style: theme.textTheme.bodyMedium?.copyWith(color: theme.colorScheme.onSurfaceVariant, height: 1.4),
          ),
          const SizedBox(height: 14),
          TextField(
            key: const Key('champ-plaque-affectation'),
            controller: _plaque,
            autofocus: true,
            textAlign: TextAlign.center,
            textCapitalization: TextCapitalization.characters,
            inputFormatters: Saisies.plaque,
            style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 3),
            decoration: decorationChampPremium(context, hint: 'AB123AB01', aide: Saisies.messagePlaque),
            onSubmitted: (_) => _envoi ? null : _valider(),
          ),
          if (_erreur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreur!)],
        ],
      ),
    );
  }
}

/// Ajouter un nouveau véhicule au parc Yango pour le chauffeur.
class _NouveauVehicule extends ConsumerStatefulWidget {
  const _NouveauVehicule({required this.inscriptionId, required this.nom});

  final String inscriptionId;
  final String nom;

  @override
  ConsumerState<_NouveauVehicule> createState() => _NouveauVehiculeState();
}

class _NouveauVehiculeState extends ConsumerState<_NouveauVehicule> {
  final _formulaire = GlobalKey<FormState>();
  final _vehicule = SaisieVehicule();
  bool _tente = false;
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    _vehicule.liberer();
    super.dispose();
  }

  Future<void> _valider() async {
    setState(() {
      _tente = true;
      _erreur = null;
    });
    final champs = _formulaire.currentState!.validate();
    final v = _vehicule.lire();
    if (!champs || v == null) return;
    setState(() => _envoi = true);
    try {
      final enAttente = await ref.read(prospectionRepositoryProvider).ajouterVehicule(widget.inscriptionId, v).ouEchec();
      if (mounted) Navigator.pop(context, enAttente);
    } on Failure catch (f) {
      if (mounted) {
        setState(() {
          _envoi = false;
          _erreur = f.message;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) => PageFormulaireGestion(
    occupe: _envoi,
    icone: Icons.directions_car_rounded,
    titre: 'Nouveau véhicule',
    sousTitre: 'Ajouté au parc Yango et lié à ${widget.nom}',
    actions: [
      TextButton(onPressed: _envoi ? null : () => Navigator.pop(context), child: const Text('Annuler')),
      BoutonDialogue(
        key: const Key('bouton-confirmer-nouveau-vehicule'),
        libelle: 'Ajouter',
        icone: Icons.check_rounded,
        occupe: _envoi,
        onPressed: _valider,
      ),
    ],
    child: Form(
      key: _formulaire,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          ChampsVehicule(saisie: _vehicule, tente: _tente, onChanged: () => setState(() {})),
          if (_erreur != null) ...[const SizedBox(height: 12), ErreurDialogue(_erreur!)],
        ],
      ),
    ),
  );
}

final _formatHeure = DateFormat("HH'h'mm", 'fr');

String _heure(DateTime d) => _formatHeure.format(d.toLocal());

/// Jusqu'à quand le prospecteur peut corriger : le délai court depuis la création du profil chez Yango.
String _fenetre(ProfilChauffeur p) {
  if (p.modifiableJusqua != null) return 'Une erreur de saisie se corrige jusqu\'à ${_heure(p.modifiableJusqua!)}.';
  final delai = p.delaiModificationMinutes;
  return delai == null
      ? 'Une erreur de saisie se corrige jusqu\'à peu après la création du profil chez Yango.'
      : 'Une erreur de saisie se corrige jusqu\'à $delai minutes après la création du profil chez Yango.';
}
