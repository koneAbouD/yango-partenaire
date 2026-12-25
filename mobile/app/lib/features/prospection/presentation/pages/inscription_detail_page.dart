import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../chauffeur/domain/entities/modification_chauffeur.dart';
import '../../../chauffeur/presentation/pages/modification_chauffeur_page.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';
import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

/// Contrôle d'un dossier : photos, données d'identité (affichage tracé), validation ou rejet.
class InscriptionDetailPage extends ConsumerStatefulWidget {
  const InscriptionDetailPage({super.key, required this.inscriptionId});

  final String inscriptionId;

  @override
  ConsumerState<InscriptionDetailPage> createState() => _InscriptionDetailPageState();
}

class _InscriptionDetailPageState extends ConsumerState<InscriptionDetailPage> {
  Identite? _identite;

  void _rafraichir() {
    ref.invalidate(inscriptionProvider(widget.inscriptionId));
    ref.invalidate(inscriptionsParEtapeProvider);
  }

  @override
  Widget build(BuildContext context) {
    final dossier = ref.watch(inscriptionProvider(widget.inscriptionId));
    final repository = ref.read(prospectionRepositoryProvider);
    final session = ref.watch(sessionProvider).valueOrNull;
    final admin = session?.estAdmin ?? false;
    // La correction est réservée à l'administrateur et au gestionnaire (pas au superviseur).
    final peutModifier = admin || (session?.roles.contains('GESTIONNAIRE') ?? false);
    return Asynchrone(
      valeur: dossier,
      reessayer: _rafraichir,
      donnees: (d) {
        final theme = Theme.of(context);
        final scheme = theme.colorScheme;
        Widget ligne(String libelle, String valeur) => Padding(
              padding: const EdgeInsets.symmetric(vertical: 6),
              child: Row(children: [
                Expanded(child: Text(libelle, style: TextStyle(color: scheme.onSurfaceVariant))),
                SelectableText(valeur, style: const TextStyle(fontWeight: FontWeight.w700)),
              ]),
            );
        final identite = CarteGestion(
          titre: 'Identité',
          sousTitre: 'Données chiffrées : chaque consultation est tracée',
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            if (_identite == null)
              Align(
                alignment: Alignment.centerLeft,
                child: OutlinedButton.icon(
                  icon: const Icon(Icons.visibility_outlined),
                  label: const Text('Afficher téléphone et permis (consultation tracée)'),
                  onPressed: () async {
                    final identite = await executer(context, () async {
                      _identite = await repository.identite(d.id).ouEchec();
                    });
                    if (identite && mounted) setState(() {});
                  },
                ),
              )
            else ...[
              ligne('Téléphone', _identite!.telephone),
              ligne('Permis', _identite!.numeroPermis),
              if (_identite!.numeroPiece != null) ligne('Pièce', _identite!.numeroPiece!),
            ],
            if (peutModifier &&
                const {StatutInscription.soumise, StatutInscription.echecCreation, StatutInscription.creee}
                    .contains(d.statut)) ...[
              const SizedBox(height: 10),
              Align(
                alignment: Alignment.centerLeft,
                child: OutlinedButton.icon(
                  key: const Key('bouton-modifier-dossier'),
                  icon: const Icon(Icons.edit_outlined),
                  label: const Text('Modifier le chauffeur'),
                  onPressed: () async {
                    // Numéro du permis en clair pour préremplir : consultation tracée, comme « Afficher ».
                    if (_identite == null) {
                      final lue = await repository.identite(d.id);
                      if (!context.mounted) return;
                      lue.match((_) {}, (i) => setState(() => _identite = i));
                    }
                    final ok = await modifierChauffeur(
                      context,
                      actuelle: IdentiteModifiable(
                        prenom: d.prenom,
                        nom: d.nom,
                        telephone: _identite?.telephone,
                        telephoneMasque: d.telephoneMasque,
                        numeroPermis: _identite?.numeroPermis,
                        permisDelivreLe: d.permisDelivreLe,
                        permisExpireLe: d.permisExpireLe,
                        dateNaissance: d.dateNaissance,
                      ),
                      enregistrer: (m) => repository.modifierDossier(d.id, m),
                      telephoneModifiable: d.statut != StatutInscription.creee,
                      nonModifiables: [
                        if (d.statut == StatutInscription.creee)
                          ('Téléphone', d.telephoneMasque, '« Changer de numéro » sur la fiche du chauffeur'),
                      ],
                      note: d.statut == StatutInscription.creee
                          ? 'Profil créé : la modification part chez Yango, puis ici.'
                          : 'Profil pas encore créé : la création chez Yango reprendra ces valeurs.',
                    );
                    if (ok && mounted) {
                      setState(() => _identite = null);
                      _rafraichir();
                    }
                  },
                ),
              ),
            ],
          ]),
        );
        final vehicule = d.vehicule == null
            ? null
            : CarteGestion(
                titre: 'Véhicule apporté',
                child: Row(key: const Key('vehicule-dossier'), children: [
                  AvatarInitiales('', icone: Icons.directions_car_rounded),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text('${d.vehicule!.libelle} · ${d.vehicule!.immatriculation}',
                          style: const TextStyle(fontWeight: FontWeight.w800)),
                      Text('${d.vehicule!.annee} · ${d.vehicule!.couleur.libelle} · boîte '
                          '${d.vehicule!.boite.libelle.toLowerCase()}',
                          style: TextStyle(color: scheme.onSurfaceVariant)),
                      if (d.vehiculeYangoCarId != null)
                        const Padding(
                          padding: EdgeInsets.only(top: 6),
                          child: PastilleStatutPremium(texte: 'Créé et lié chez Yango', couleur: Colors.green),
                        ),
                      if (d.vehiculeErreur != null)
                        Padding(
                          padding: const EdgeInsets.only(top: 6),
                          child: Text('Refus Yango : ${d.vehiculeErreur}', style: TextStyle(color: scheme.error)),
                        ),
                    ]),
                  ),
                ]),
              );
        final photos = CarteGestion(
          titre: 'Photos',
          sousTitre: 'Prises dans l\'application, datées et géolocalisées',
          child: Wrap(spacing: 12, runSpacing: 12, children: [
            for (final type in TypeDocument.values.where(
                (t) => TypeDocument.aSaisir.contains(t) || d.documents.any((doc) => doc.type == t)))
              _Photo(inscriptionId: d.id, document: d.documents.where((doc) => doc.type == type).firstOrNull, type: type),
          ]),
        );
        return ContenuGestion(
          onRefresh: () async => _rafraichir(),
          children: [
            CarteVedette(
              child: Row(children: [
                Container(
                  width: 56,
                  height: 56,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
                  child: Text(AvatarInitiales.initiales(d.nomComplet),
                      style: TextStyle(fontWeight: FontWeight.w900, fontSize: 20, color: scheme.onPrimaryContainer)),
                ),
                const SizedBox(width: 16),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(d.nomComplet,
                        style: theme.textTheme.titleLarge
                            ?.copyWith(fontWeight: FontWeight.w900, color: scheme.onPrimaryContainer)),
                    Text('Soumis le ${dateHeure(d.soumiseLe)} · ${d.telephoneMasque}',
                        style: TextStyle(color: scheme.onPrimaryContainer)),
                  ]),
                ),
                PastilleInscription(d.statut),
              ]),
            ),
            if (d.signauxFraude.isNotEmpty) ...[
              espaceGestion,
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(14)),
                child: Row(children: [
                  Icon(Icons.warning_amber_rounded, color: scheme.onErrorContainer),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text('Signaux anti-fraude',
                          style: TextStyle(fontWeight: FontWeight.w800, color: scheme.onErrorContainer)),
                      Text(d.signauxFraude.join(', '), style: TextStyle(color: scheme.onErrorContainer)),
                    ]),
                  ),
                ]),
              ),
            ],
            if (d.motif != null) ...[espaceGestion, NoteGestion('Motif : ${d.motif}')],
            if (d.erreurYango != null) ...[
              espaceGestion,
              NoteGestion('Yango : ${d.erreurYango}', icone: Icons.sync_problem_outlined),
            ],
            espaceGestion,
            LayoutBuilder(
              builder: (context, c) => c.maxWidth < 900
                  ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                      identite,
                      if (vehicule != null) ...[espaceGestion, vehicule],
                      espaceGestion,
                      photos,
                    ])
                  : Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Expanded(
                        flex: 2,
                        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                          identite,
                          if (vehicule != null) ...[espaceGestion, vehicule],
                        ]),
                      ),
                      const SizedBox(width: 18),
                      Expanded(flex: 3, child: photos),
                    ]),
            ),
            if (d.statut == StatutInscription.soumise ||
                (admin && (d.statut == StatutInscription.soumise || d.statut == StatutInscription.creee))) ...[
              espaceGestion,
              CarteGestion(
                titre: 'Décision',
                sousTitre: d.statut == StatutInscription.soumise
                    ? 'Valider crée le profil du chauffeur chez Yango (et son véhicule s\'il en apporte un)'
                    : null,
                child: Wrap(spacing: 10, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: [
                  if (d.statut == StatutInscription.soumise) ...[
                    FilledButton.icon(
                      icon: const Icon(Icons.check),
                      label: const Text('Valider et créer chez Yango'),
                      onPressed: () async {
                        if (await executer(context, () => repository.valider(d.id).ouEchec(), succes: 'Dossier validé')) {
                          _rafraichir();
                        }
                      },
                    ),
                    OutlinedButton.icon(
                      icon: Icon(Icons.close, color: scheme.error),
                      label: Text('Rejeter', style: TextStyle(color: scheme.error)),
                      onPressed: () async {
                        final motif = await demanderTexte(context, titre: 'Rejeter le dossier', libelle: 'Motif');
                        if (motif == null || !context.mounted) return;
                        if (await executer(context, () => repository.rejeter(d.id, motif).ouEchec(),
                            succes: 'Dossier rejeté')) {
                          _rafraichir();
                        }
                      },
                    ),
                  ],
                  if (admin && (d.statut == StatutInscription.soumise || d.statut == StatutInscription.creee))
                    TextButton.icon(
                      icon: const Icon(Icons.report_outlined),
                      label: const Text('Déclarer frauduleux (primes reprises)'),
                      onPressed: () async {
                        final motif = await demanderTexte(context, titre: 'Fraude', libelle: 'Motif');
                        if (motif == null || !context.mounted) return;
                        if (await executer(context, () => repository.declarerFraude(d.id, motif).ouEchec(),
                            succes: 'Fraude enregistrée')) {
                          _rafraichir();
                        }
                      },
                    ),
                ]),
              ),
            ],
          ],
        );
      },
    );
  }
}

class _Photo extends ConsumerWidget {
  const _Photo({required this.inscriptionId, required this.document, required this.type});

  final String inscriptionId;
  final DocumentInscription? document;
  final TypeDocument type;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final contenu = document == null ? null : ref.watch(photoProvider((inscriptionId, document!.id)));
    return SizedBox(
      width: 200,
      child: Card(
        elevation: 0,
        clipBehavior: Clip.antiAlias,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
          side: BorderSide(color: Theme.of(context).colorScheme.outlineVariant.withValues(alpha: 0.6)),
        ),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          SizedBox(
            height: 140,
            child: contenu == null
                ? const Center(child: Text('Absente'))
                : contenu.when(
                    data: (octets) => Image.memory(Uint8List.fromList(octets), fit: BoxFit.cover),
                    loading: () => const Center(child: CircularProgressIndicator()),
                    error: (_, _) => const Center(child: Icon(Icons.broken_image_outlined)),
                  ),
          ),
          Padding(
            padding: const EdgeInsets.all(8),
            child: Text(document == null ? type.libelle : '${type.libelle}\n${dateHeure(document!.prisLe)}',
                style: Theme.of(context).textTheme.bodySmall),
          ),
        ]),
      ),
    );
  }
}
