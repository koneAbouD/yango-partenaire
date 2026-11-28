import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:uuid/uuid.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/selecteur_date.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';

/// Saisie d'un dossier (section 6.2, étape 1), utilisable hors ligne : le dossier est d'abord enregistré sur le
/// téléphone, puis envoyé dès que le réseau le permet. Trois étapes (identité, permis — qui sert de pièce
/// d'identité —, photo du permis) suivies par une jauge. Le véhicule se gère ensuite depuis le profil du chauffeur
/// (ADR 0024) : il
/// créé dans le parc Yango et lié au chauffeur (ADR 0019).
class NouvelleInscriptionPage extends ConsumerStatefulWidget {
  const NouvelleInscriptionPage({super.key});

  @override
  ConsumerState<NouvelleInscriptionPage> createState() => _NouvelleInscriptionPageState();
}

class _NouvelleInscriptionPageState extends ConsumerState<NouvelleInscriptionPage> {
  final _formulaire = GlobalKey<FormState>();
  final _id = const Uuid().v4();
  final _prenom = TextEditingController();
  final _nom = TextEditingController();
  final _telephone = TextEditingController();
  final _permis = TextEditingController();
  DateTime? _delivreLe;
  DateTime? _expireLe;
  DateTime? _naissance;
  final Map<TypeDocument, PhotoBrouillon> _photos = {};
  TypeDocument? _photoEnCours;
  bool _enregistrement = false;

  /// Après une première tentative, les manques (dates, photos) s'affichent sur place.
  bool _tente = false;

  /// Dossier enregistré : la page se ferme sans demander confirmation.
  bool _termine = false;

  bool get _occupe => _enregistrement || _photoEnCours != null;

  List<TextEditingController> get _champs => [_prenom, _nom, _telephone, _permis];

  @override
  void initState() {
    super.initState();
    for (final c in _champs) {
      c.addListener(_rafraichir);
    }
  }

  void _rafraichir() => setState(() {});

  @override
  void dispose() {
    for (final c in _champs) {
      c.dispose();
    }
    super.dispose();
  }

  static bool _rempli(TextEditingController c) => c.text.trim().isNotEmpty;

  String get _chiffresTelephone => _telephone.text.replaceAll(RegExp(r'[^0-9]'), '');

  bool get _identiteComplete =>
      Saisies.validerNom(_prenom.text) == null && Saisies.validerNom(_nom.text) == null && _chiffresTelephone.length == 10;
  bool get _permisComplet => Saisies.validerDocument(_permis.text) == null && _delivreLe != null && _expireLe != null;
  int get _photosPrises => TypeDocument.obligatoires.where(_photos.containsKey).length;
  bool get _photosCompletes => _photosPrises == TypeDocument.obligatoires.length;
  int get _sectionsCompletes => [_identiteComplete, _permisComplet, _photosCompletes].where((e) => e).length;

  bool get _modifie =>
      _champs.any(_rempli) ||
      _delivreLe != null ||
      _expireLe != null ||
      _naissance != null ||
      _photos.isNotEmpty;

  Future<void> _photo(TypeDocument type) async {
    setState(() => _photoEnCours = type);
    final messager = ScaffoldMessenger.of(context);
    final resultat = await ref.read(captureRepositoryProvider).prendrePhoto();
    await resultat.fold((f) async => messager.showSnackBar(SnackBar(content: Text(f.message))), (photo) async {
      if (photo == null) return;
      final chemin = await ref.read(brouillonRepositoryProvider).conserverPhoto(_id, type.code, photo.octets).ouEchec();
      if (!mounted) return;
      setState(
        () => _photos[type] = PhotoBrouillon(
          type: type,
          chemin: chemin,
          latitude: photo.latitude,
          longitude: photo.longitude,
          prisLe: photo.prisLe,
        ),
      );
    });
    if (mounted) setState(() => _photoEnCours = null);
  }

  Future<void> _date(
    String titre,
    DateTime initiale,
    DateTime premiere,
    DateTime derniere,
    void Function(DateTime) choisir,
  ) async {
    final choisie = await choisirDate(
      context,
      titre: titre,
      initiale: initiale,
      premiere: premiere,
      derniere: derniere,
    );
    if (choisie != null) setState(() => choisir(choisie));
  }

  Future<void> _enregistrer({required bool envoyer}) async {
    FocusScope.of(context).unfocus();
    setState(() => _tente = true);
    final champsValides = _formulaire.currentState!.validate();
    final messager = ScaffoldMessenger.of(context);
    if (!champsValides) {
      messager.showSnackBar(const SnackBar(content: Text('Complétez les champs signalés en rouge.')));
      return;
    }
    if (_delivreLe == null || _expireLe == null) {
      messager.showSnackBar(const SnackBar(content: Text('Renseignez les dates du permis.')));
      return;
    }
    final manquantes = TypeDocument.obligatoires.where((t) => !_photos.containsKey(t)).map((t) => t.libelle);
    if (manquantes.isNotEmpty) {
      messager.showSnackBar(SnackBar(content: Text('Photos manquantes : ${manquantes.join(', ')}')));
      return;
    }
    setState(() => _enregistrement = true);
    final locale = ref.read(brouillonRepositoryProvider);
    // La photo du permis, obligatoire, situe la saisie.
    final premiere = _photos[TypeDocument.permis]!;
    final brouillon = Brouillon(
      id: _id,
      prenom: Saisies.nettoyer(_prenom.text),
      nom: Saisies.nettoyer(_nom.text),
      telephone: _chiffresTelephone,
      numeroPermis: Saisies.nettoyer(_permis.text),
      permisDelivreLe: _delivreLe!,
      permisExpireLe: _expireLe!,
      dateNaissance: _naissance,
      saisieLe: DateTime.now(),
      appareilId: await locale.identifiantAppareil(),
      latitude: premiere.latitude,
      longitude: premiere.longitude,
      photos: _photos.values.toList(),
    );
    final enregistre = await locale.enregistrer(brouillon);
    if (enregistre.isLeft()) {
      setState(() => _enregistrement = false);
      messager.showSnackBar(SnackBar(content: Text(enregistre.getLeft().toNullable()!.message)));
      return;
    }
    var message = 'Dossier enregistré sur le téléphone. Envoyez-le dès que le réseau revient.';
    if (envoyer) {
      final bilan = await ref.read(envoyerBrouillonsProvider).executer();
      message = bilan.enAttente == 0
          ? 'Dossier envoyé pour validation.'
          : 'Dossier enregistré, envoi impossible pour l\'instant : ${bilan.erreurs.first}';
    }
    if (!mounted) return;
    _termine = true;
    messager.showSnackBar(SnackBar(content: Text(message)));
    context.pop();
  }

  Future<void> _quitter() async {
    final quitter = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.edit_note_rounded),
        title: const Text('Abandonner ce dossier ?'),
        content: const Text(
          'Les informations et les photos saisies seront perdues. Pour les garder, enregistrez le dossier sur le '
          'téléphone.',
          textAlign: TextAlign.center,
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Continuer la saisie')),
          FilledButton(
            key: const Key('confirmer-abandon'),
            onPressed: () => Navigator.pop(context, true),
            style: FilledButton.styleFrom(
              backgroundColor: Theme.of(context).colorScheme.error,
              foregroundColor: Theme.of(context).colorScheme.onError,
            ),
            child: const Text('Abandonner'),
          ),
        ],
      ),
    );
    if (quitter == true && mounted) {
      _termine = true;
      context.pop();
    }
  }

  @override
  Widget build(BuildContext context) {
    final aujourdhui = DateTime.now();
    return PopScope(
      canPop: _termine || !_modifie,
      onPopInvokedWithResult: (aQuitte, _) {
        if (!aQuitte && !_occupe) _quitter();
      },
      child: Scaffold(
        appBar: const AppHeader(title: 'Nouvelle inscription'),
        bottomNavigationBar: _Actions(
          occupe: _enregistrement,
          desactive: _occupe,
          onEnvoyer: () => _enregistrer(envoyer: true),
          onEnregistrer: () => _enregistrer(envoyer: false),
        ),
        body: AbsorbPointer(
          absorbing: _occupe,
          child: Form(
            key: _formulaire,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
              children: [
                _Avancement(sections: _sectionsCompletes),
                const SizedBox(height: 22),
                _EnTeteSection(numero: 1, titre: 'Identité du chauffeur', complete: _identiteComplete),
                CartePremium(
                  child: Column(
                    children: [
                      TextFormField(
                        key: const Key('champ-nom'),
                        controller: _nom,
                        textCapitalization: TextCapitalization.words,
                        textInputAction: TextInputAction.next,
                        decoration: _decoration(context, 'Nom', Icons.badge_outlined),
                        inputFormatters: Saisies.nom,
                        validator: Saisies.validerNom,
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        key: const Key('champ-prenom'),
                        controller: _prenom,
                        textCapitalization: TextCapitalization.words,
                        textInputAction: TextInputAction.next,
                        decoration: _decoration(context, 'Prénom', Icons.person_outline_rounded),
                        inputFormatters: Saisies.nom,
                        validator: Saisies.validerNom,
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        key: const Key('champ-telephone'),
                        controller: _telephone,
                        keyboardType: TextInputType.phone,
                        textInputAction: TextInputAction.next,
                        inputFormatters: [FormateurTelephone()],
                        decoration: _decoration(
                          context,
                          'Téléphone',
                          Icons.phone_iphone_rounded,
                          hint: '07 00 00 00 00',
                        ),
                        validator: (_) => _chiffresTelephone.length != 10 ? 'Numéro à 10 chiffres' : null,
                      ),
                      const SizedBox(height: 12),
                      _ChampDate(
                        cle: const Key('date-naissance'),
                        libelle: 'Date de naissance',
                        facultatif: true,
                        valeur: _naissance,
                        onTap: () => _date(
                          'Date de naissance',
                          DateTime(aujourdhui.year - 30),
                          DateTime(1940),
                          DateTime(aujourdhui.year - 18),
                          (d) => _naissance = d,
                        ),
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 22),
                _EnTeteSection(numero: 2, titre: 'Permis de conduire', complete: _permisComplet),
                CartePremium(
                  child: Column(
                    children: [
                      TextFormField(
                        key: const Key('champ-permis'),
                        controller: _permis,
                        textCapitalization: TextCapitalization.characters,
                        textInputAction: TextInputAction.next,
                        decoration: _decoration(
                          context,
                          'Numéro du permis',
                          Icons.credit_card_rounded,
                          aide: 'Le permis sert de pièce d\'identité.',
                        ),
                        inputFormatters: Saisies.document,
                        validator: Saisies.validerDocument,
                      ),
                      const SizedBox(height: 12),
                      Row(
                        children: [
                          Expanded(
                            child: _ChampDate(
                              cle: const Key('date-delivrance'),
                              libelle: 'Délivré le',
                              valeur: _delivreLe,
                              manquant: _tente && _delivreLe == null,
                              onTap: () => _date(
                                'Délivré le',
                                DateTime(aujourdhui.year - 2),
                                DateTime(1970),
                                aujourdhui,
                                (d) => _delivreLe = d,
                              ),
                            ),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: _ChampDate(
                              cle: const Key('date-expiration'),
                              libelle: 'Expire le',
                              valeur: _expireLe,
                              manquant: _tente && _expireLe == null,
                              onTap: () => _date(
                                'Expire le',
                                DateTime(aujourdhui.year + 2),
                                aujourdhui,
                                DateTime(aujourdhui.year + 20),
                                (d) => _expireLe = d,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 22),
                _EnTeteSection(
                  numero: 3,
                  titre: 'Photos',
                  complete: _photosCompletes,
                  detail: '$_photosPrises / ${TypeDocument.obligatoires.length}',
                ),
                _GrillePhotos(photos: _photos, enCours: _photoEnCours, signalerManques: _tente, onPrendre: _photo),
                const SizedBox(height: 12),
                _Rappel(
                  icone: Icons.location_on_outlined,
                  texte:
                      'Photos prises à l\'appareil photo uniquement, datées et géolocalisées : elles prouvent que '
                      'le dossier a été monté sur place.',
                ),
                const SizedBox(height: 8),
                _Rappel(
                  icone: Icons.cloud_off_rounded,
                  texte:
                      'Pas de réseau ? Enregistrez le dossier sur le téléphone : il partira depuis l\'accueil dès '
                      'que la connexion revient.',
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  static InputDecoration _decoration(
    BuildContext context,
    String libelle,
    IconData? icone, {
    String? hint,
    String? aide,
  }) => decorationChampPremium(context, icone: icone, hint: hint, aide: aide).copyWith(labelText: libelle);
}

/// Carte vedette : avancement du dossier, section par section.
class _Avancement extends StatelessWidget {
  const _Avancement({required this.sections});

  static const total = 3;
  final int sections;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final complet = sections == total;
    return CarteVedette(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Container(
                width: 44,
                height: 44,
                decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
                child: Icon(complet ? Icons.task_alt_rounded : Icons.assignment_ind_outlined, color: scheme.primary),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      complet ? 'Dossier complet' : 'Nouveau chauffeur',
                      style: theme.textTheme.titleMedium?.copyWith(
                        fontWeight: FontWeight.w800,
                        color: scheme.onPrimaryContainer,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      complet ? 'Vérifiez une dernière fois, puis envoyez.' : 'Trois étapes, environ 3 minutes.',
                      style: theme.textTheme.bodySmall?.copyWith(color: scheme.onPrimaryContainer),
                    ),
                  ],
                ),
              ),
              Text(
                '$sections/$total',
                key: const Key('avancement-inscription'),
                style: theme.textTheme.titleLarge?.copyWith(
                  fontWeight: FontWeight.w800,
                  color: scheme.onPrimaryContainer,
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),
          JaugePremium(valeur: sections / total, surVedette: true, atteinte: complet),
        ],
      ),
    );
  }
}

/// Titre numéroté d'une section ; la pastille passe au vert quand la section est complète.
class _EnTeteSection extends StatelessWidget {
  const _EnTeteSection({required this.numero, required this.titre, required this.complete, this.detail});

  final int numero;
  final String titre;
  final bool complete;
  final String? detail;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.only(left: 4, bottom: 10),
      child: Row(
        children: [
          AnimatedContainer(
            duration: const Duration(milliseconds: 250),
            width: 26,
            height: 26,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              color: complete ? Colors.green.shade600 : scheme.primaryContainer,
              shape: BoxShape.circle,
            ),
            child: complete
                ? const Icon(Icons.check_rounded, size: 16, color: Colors.white)
                : Text(
                    '$numero',
                    style: theme.textTheme.labelMedium?.copyWith(
                      fontWeight: FontWeight.w800,
                      color: scheme.onPrimaryContainer,
                    ),
                  ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Text(titre, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
          ),
          if (detail != null)
            Text(
              detail!,
              style: theme.textTheme.labelLarge?.copyWith(
                fontWeight: FontWeight.w700,
                color: complete ? Colors.green.shade700 : scheme.onSurfaceVariant,
              ),
            ),
        ],
      ),
    );
  }
}

/// Champ de date, présenté comme les champs de saisie : on le touche pour ouvrir le calendrier.
class _ChampDate extends StatelessWidget {
  const _ChampDate({
    required this.cle,
    required this.libelle,
    required this.valeur,
    required this.onTap,
    this.facultatif = false,
    this.manquant = false,
  });

  final Key cle;
  final String libelle;
  final DateTime? valeur;
  final VoidCallback onTap;
  final bool facultatif;
  final bool manquant;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final rayon = BorderRadius.circular(rayonChampPremium);
    return Material(
      color: scheme.surfaceContainerLow,
      shape: RoundedRectangleBorder(
        borderRadius: rayon,
        side: BorderSide(color: manquant ? scheme.error : scheme.outlineVariant.withValues(alpha: 0.5)),
      ),
      child: InkWell(
        key: cle,
        borderRadius: rayon,
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Row(
            children: [
              Icon(Icons.event_rounded, color: manquant ? scheme.error : scheme.onSurfaceVariant),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      facultatif ? '$libelle (facultatif)' : libelle,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.labelSmall?.copyWith(
                        color: manquant ? scheme.error : scheme.onSurfaceVariant,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      valeur == null ? (manquant ? 'À choisir' : 'Choisir') : date(valeur!),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.bodyLarge?.copyWith(
                        fontWeight: valeur == null ? FontWeight.w500 : FontWeight.w700,
                        color: valeur == null
                            ? (manquant ? scheme.error : scheme.onSurfaceVariant.withValues(alpha: 0.7))
                            : scheme.onSurface,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Les quatre photos en grille : état, heure de prise, et le geste « Prendre » ou « Reprendre ».
class _GrillePhotos extends StatelessWidget {
  const _GrillePhotos({
    required this.photos,
    required this.enCours,
    required this.signalerManques,
    required this.onPrendre,
  });

  final Map<TypeDocument, PhotoBrouillon> photos;
  final TypeDocument? enCours;
  final bool signalerManques;
  final void Function(TypeDocument) onPrendre;

  static IconData _icone(TypeDocument type) => switch (type) {
    TypeDocument.permis => Icons.credit_card_rounded,
    TypeDocument.pieceIdentite => Icons.perm_identity_rounded,
    TypeDocument.photoChauffeur => Icons.face_retouching_natural_rounded,
    TypeDocument.vehicule => Icons.directions_car_rounded,
  };

  @override
  Widget build(BuildContext context) {
    final tuiles = [
      for (final type in TypeDocument.aSaisir)
        _TuilePhoto(
          type: type,
          icone: _icone(type),
          photo: photos[type],
          enCours: enCours == type,
          manquante: signalerManques && TypeDocument.obligatoires.contains(type) && !photos.containsKey(type),
          onPrendre: () => onPrendre(type),
        ),
    ];
    return Column(
      children: [
        for (var i = 0; i < tuiles.length; i += 2) ...[
          if (i > 0) const SizedBox(height: 10),
          IntrinsicHeight(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Expanded(child: tuiles[i]),
                const SizedBox(width: 10),
                Expanded(child: i + 1 < tuiles.length ? tuiles[i + 1] : const SizedBox()),
              ],
            ),
          ),
        ],
      ],
    );
  }
}

class _TuilePhoto extends StatelessWidget {
  const _TuilePhoto({
    required this.type,
    required this.icone,
    required this.photo,
    required this.enCours,
    required this.manquante,
    required this.onPrendre,
  });

  final TypeDocument type;
  final IconData icone;
  final PhotoBrouillon? photo;
  final bool enCours;
  final bool manquante;
  final VoidCallback onPrendre;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final prise = photo != null;
    final facultative = !TypeDocument.obligatoires.contains(type);
    final vert = Colors.green.shade600;
    return Material(
      key: Key('photo-${type.code}'),
      color: prise ? Colors.green.shade50 : scheme.surfaceContainerLowest,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: BorderSide(
          color: manquante
              ? scheme.error
              : prise
              ? vert.withValues(alpha: 0.5)
              : scheme.outlineVariant.withValues(alpha: 0.6),
          width: manquante ? 1.4 : 1,
        ),
      ),
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: onPrendre,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(12, 14, 12, 10),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Container(
                    width: 40,
                    height: 40,
                    decoration: BoxDecoration(
                      color: prise ? vert : scheme.primaryContainer,
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: enCours
                        ? Padding(
                            padding: const EdgeInsets.all(10),
                            child: CircularProgressIndicator(strokeWidth: 2.2, color: scheme.onPrimaryContainer),
                          )
                        : Icon(
                            prise ? Icons.check_rounded : icone,
                            color: prise ? Colors.white : scheme.onPrimaryContainer,
                            size: 22,
                          ),
                  ),
                  const Spacer(),
                  if (facultative && !prise)
                    Text('Facultatif', style: theme.textTheme.labelSmall?.copyWith(color: scheme.onSurfaceVariant)),
                ],
              ),
              const SizedBox(height: 10),
              Text(type.libelle, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
              const SizedBox(height: 2),
              Text(
                prise
                    ? 'Prise ${dateHeure(photo!.prisLe)}'
                    : manquante
                    ? 'Photo obligatoire'
                    : 'Non prise',
                style: theme.textTheme.bodySmall?.copyWith(
                  color: manquante ? scheme.error : (prise ? Colors.green.shade800 : scheme.onSurfaceVariant),
                ),
              ),
              const SizedBox(height: 6),
              Align(
                alignment: Alignment.centerLeft,
                child: TextButton.icon(
                  onPressed: onPrendre,
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(horizontal: 8),
                    visualDensity: VisualDensity.compact,
                  ),
                  icon: Icon(prise ? Icons.refresh_rounded : Icons.photo_camera_outlined, size: 18),
                  label: Text(prise ? 'Reprendre' : 'Prendre', style: const TextStyle(fontWeight: FontWeight.w700)),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Rappel extends StatelessWidget {
  const _Rappel({required this.icone, required this.texte});

  final IconData icone;
  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 4),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icone, size: 18, color: scheme.onSurfaceVariant),
          const SizedBox(width: 8),
          Expanded(
            child: Text(texte, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4)),
          ),
        ],
      ),
    );
  }
}

/// Actions fixées en bas de l'écran : envoyer, ou garder le dossier sur le téléphone (hors ligne).
class _Actions extends StatelessWidget {
  const _Actions({required this.occupe, required this.desactive, required this.onEnvoyer, required this.onEnregistrer});

  final bool occupe;
  final bool desactive;
  final VoidCallback onEnvoyer;
  final VoidCallback onEnregistrer;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return DecoratedBox(
      decoration: BoxDecoration(
        color: scheme.surface,
        border: Border(top: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.5))),
      ),
      child: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              FilledButton(
                key: const Key('bouton-enregistrer-envoyer'),
                onPressed: desactive ? null : onEnvoyer,
                style: styleBoutonPrincipal(),
                child: contenuBouton(context, 'Enregistrer et envoyer', icone: Icons.send_rounded, occupe: occupe),
              ),
              const SizedBox(height: 4),
              TextButton.icon(
                key: const Key('bouton-enregistrer-hors-ligne'),
                onPressed: desactive ? null : onEnregistrer,
                icon: const Icon(Icons.save_alt_rounded, size: 20),
                label: const Text(
                  'Garder sur le téléphone (hors ligne)',
                  style: TextStyle(fontWeight: FontWeight.w600),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
