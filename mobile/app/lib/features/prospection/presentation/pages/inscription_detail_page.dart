import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/inscription.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';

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
    ref.invalidate(inscriptionsParStatutProvider);
  }

  @override
  Widget build(BuildContext context) {
    final dossier = ref.watch(inscriptionProvider(widget.inscriptionId));
    final repository = ref.read(prospectionRepositoryProvider);
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    return Asynchrone(
      valeur: dossier,
      reessayer: _rafraichir,
      donnees: (d) => ListView(padding: const EdgeInsets.all(16), children: [
        Row(children: [
          Expanded(child: Text(d.nomComplet, style: Theme.of(context).textTheme.headlineSmall)),
          PastilleInscription(d.statut),
        ]),
        Text('Soumis le ${dateHeure(d.soumiseLe)} · ${d.telephoneMasque}'),
        if (d.signauxFraude.isNotEmpty)
          Card(
            color: Theme.of(context).colorScheme.errorContainer,
            child: ListTile(
                leading: const Icon(Icons.warning_amber),
                title: const Text('Signaux anti-fraude'),
                subtitle: Text(d.signauxFraude.join(', '))),
          ),
        if (d.motif != null) Text('Motif : ${d.motif}'),
        if (d.erreurYango != null) Text('Yango : ${d.erreurYango}', style: TextStyle(color: Theme.of(context).colorScheme.error)),
        const SizedBox(height: 12),
        if (_identite == null)
          OutlinedButton.icon(
            icon: const Icon(Icons.visibility_outlined),
            label: const Text('Afficher téléphone, permis et pièce (consultation tracée)'),
            onPressed: () async {
              final identite = await executer(context, () async {
                _identite = await repository.identite(d.id).ouEchec();
              });
              if (identite && mounted) setState(() {});
            },
          )
        else
          Card(
            child: Column(children: [
              ListTile(dense: true, title: const Text('Téléphone'), trailing: Text(_identite!.telephone)),
              ListTile(dense: true, title: const Text('Permis'), trailing: Text(_identite!.numeroPermis)),
              ListTile(dense: true, title: const Text('Pièce'), trailing: Text(_identite!.numeroPiece)),
            ]),
          ),
        const SizedBox(height: 12),
        Text('Photos', style: Theme.of(context).textTheme.titleMedium),
        Wrap(spacing: 8, runSpacing: 8, children: [
          for (final type in TypeDocument.values)
            _Photo(inscriptionId: d.id, document: d.documents.where((doc) => doc.type == type).firstOrNull, type: type),
        ]),
        const SizedBox(height: 16),
        if (d.statut == StatutInscription.soumise)
          Wrap(spacing: 8, children: [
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
              icon: const Icon(Icons.close),
              label: const Text('Rejeter'),
              onPressed: () async {
                final motif = await demanderTexte(context, titre: 'Rejeter le dossier', libelle: 'Motif');
                if (motif == null || !context.mounted) return;
                if (await executer(context, () => repository.rejeter(d.id, motif).ouEchec(), succes: 'Dossier rejeté')) {
                  _rafraichir();
                }
              },
            ),
          ]),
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
        clipBehavior: Clip.antiAlias,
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
