import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:uuid/uuid.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/utils/formatters.dart';
import '../../domain/entities/brouillon.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';
import '../../../../core/widgets/app_header.dart';

/// Saisie d'un dossier (section 6.2, étape 1), utilisable hors ligne : le dossier est d'abord enregistré sur le
/// téléphone, puis envoyé dès que le réseau le permet.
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
  final _piece = TextEditingController();
  DateTime? _delivreLe;
  DateTime? _expireLe;
  DateTime? _naissance;
  final Map<TypeDocument, PhotoBrouillon> _photos = {};
  bool _occupe = false;

  @override
  void dispose() {
    for (final c in [_prenom, _nom, _telephone, _permis, _piece]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _photo(TypeDocument type) async {
    setState(() => _occupe = true);
    final messager = ScaffoldMessenger.of(context);
    final resultat = await ref.read(captureRepositoryProvider).prendrePhoto();
    await resultat.fold(
      (f) async => messager.showSnackBar(SnackBar(content: Text(f.message))),
      (photo) async {
        if (photo == null) return;
        final chemin = await ref.read(brouillonRepositoryProvider).conserverPhoto(_id, type.code, photo.octets).ouEchec();
        setState(() => _photos[type] = PhotoBrouillon(
            type: type, chemin: chemin, latitude: photo.latitude, longitude: photo.longitude, prisLe: photo.prisLe));
      },
    );
    if (mounted) setState(() => _occupe = false);
  }

  Future<void> _date(String titre, DateTime initiale, DateTime premiere, DateTime derniere,
      void Function(DateTime) choisir) async {
    final choisie = await showDatePicker(
        context: context, helpText: titre, initialDate: initiale, firstDate: premiere, lastDate: derniere);
    if (choisie != null) setState(() => choisir(choisie));
  }

  Future<void> _enregistrer({required bool envoyer}) async {
    if (!_formulaire.currentState!.validate()) return;
    final messager = ScaffoldMessenger.of(context);
    if (_delivreLe == null || _expireLe == null) {
      messager.showSnackBar(const SnackBar(content: Text('Renseignez les dates du permis.')));
      return;
    }
    final manquantes = TypeDocument.obligatoires.where((t) => !_photos.containsKey(t)).map((t) => t.libelle);
    if (manquantes.isNotEmpty) {
      messager.showSnackBar(SnackBar(content: Text('Photos manquantes : ${manquantes.join(', ')}')));
      return;
    }
    setState(() => _occupe = true);
    final locale = ref.read(brouillonRepositoryProvider);
    final premiere = _photos[TypeDocument.photoChauffeur]!;
    final brouillon = Brouillon(
      id: _id,
      prenom: _prenom.text.trim(),
      nom: _nom.text.trim(),
      telephone: _telephone.text.trim(),
      numeroPermis: _permis.text.trim(),
      numeroPiece: _piece.text.trim(),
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
      setState(() => _occupe = false);
      messager.showSnackBar(SnackBar(content: Text(enregistre.getLeft().toNullable()!.message)));
      return;
    }
    var message = 'Dossier enregistré sur le téléphone.';
    if (envoyer) {
      final bilan = await ref.read(envoyerBrouillonsProvider).executer();
      message = bilan.enAttente == 0
          ? 'Dossier envoyé pour validation.'
          : 'Dossier enregistré, envoi impossible pour l\'instant : ${bilan.erreurs.first}';
    }
    if (!mounted) return;
    messager.showSnackBar(SnackBar(content: Text(message)));
    context.pop();
  }

  @override
  Widget build(BuildContext context) {
    final aujourdhui = DateTime.now();
    String? obligatoire(String? v) => v == null || v.trim().isEmpty ? 'Obligatoire' : null;
    return Scaffold(
      appBar: const AppHeader(title: 'Nouvelle inscription'),
      body: AbsorbPointer(
        absorbing: _occupe,
        child: Form(
          key: _formulaire,
          child: ListView(padding: const EdgeInsets.all(16), children: [
            TextFormField(
                key: const Key('champ-prenom'),
                controller: _prenom,
                decoration: const InputDecoration(labelText: 'Prénom'),
                validator: obligatoire),
            const SizedBox(height: 12),
            TextFormField(
                key: const Key('champ-nom'),
                controller: _nom,
                decoration: const InputDecoration(labelText: 'Nom'),
                validator: obligatoire),
            const SizedBox(height: 12),
            TextFormField(
              key: const Key('champ-telephone'),
              controller: _telephone,
              keyboardType: TextInputType.phone,
              inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[0-9+ ]'))],
              decoration: const InputDecoration(labelText: 'Téléphone', hintText: '07 00 00 00 00'),
              validator: (v) => (v ?? '').replaceAll(RegExp(r'[^0-9]'), '').length < 10 ? 'Numéro incomplet' : null,
            ),
            const SizedBox(height: 12),
            TextFormField(
                key: const Key('champ-permis'),
                controller: _permis,
                decoration: const InputDecoration(labelText: 'N° du permis'),
                validator: obligatoire),
            const SizedBox(height: 8),
            Row(children: [
              Expanded(
                child: OutlinedButton(
                  key: const Key('date-delivrance'),
                  onPressed: () => _date('Délivré le', DateTime(aujourdhui.year - 2), DateTime(1970), aujourdhui,
                      (d) => _delivreLe = d),
                  child: Text(_delivreLe == null ? 'Délivré le…' : 'Délivré le ${date(_delivreLe!)}'),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: OutlinedButton(
                  key: const Key('date-expiration'),
                  onPressed: () => _date('Expire le', DateTime(aujourdhui.year + 2), aujourdhui,
                      DateTime(aujourdhui.year + 20), (d) => _expireLe = d),
                  child: Text(_expireLe == null ? 'Expire le…' : 'Expire le ${date(_expireLe!)}'),
                ),
              ),
            ]),
            const SizedBox(height: 12),
            TextFormField(
                key: const Key('champ-piece'),
                controller: _piece,
                decoration: const InputDecoration(labelText: 'N° de la pièce d\'identité'),
                validator: obligatoire),
            const SizedBox(height: 8),
            OutlinedButton(
              onPressed: () => _date('Date de naissance', DateTime(aujourdhui.year - 30), DateTime(1940),
                  DateTime(aujourdhui.year - 18), (d) => _naissance = d),
              child: Text(_naissance == null ? 'Date de naissance (facultatif)' : 'Né(e) le ${date(_naissance!)}'),
            ),
            const SizedBox(height: 16),
            Text('Photos (appareil photo uniquement)', style: Theme.of(context).textTheme.titleMedium),
            for (final type in TypeDocument.values)
              ListTile(
                key: Key('photo-${type.code}'),
                contentPadding: EdgeInsets.zero,
                leading: Icon(_photos.containsKey(type) ? Icons.check_circle : Icons.photo_camera_outlined,
                    color: _photos.containsKey(type) ? Colors.green : null),
                title: Text(type.libelle + (TypeDocument.obligatoires.contains(type) ? '' : ' (facultatif)')),
                subtitle: _photos[type] == null ? null : Text('Prise le ${dateHeure(_photos[type]!.prisLe)}'),
                trailing: TextButton(
                    onPressed: () => _photo(type), child: Text(_photos.containsKey(type) ? 'Reprendre' : 'Prendre')),
              ),
            const SizedBox(height: 16),
            FilledButton(
              key: const Key('bouton-enregistrer-envoyer'),
              onPressed: () => _enregistrer(envoyer: true),
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
              child: _occupe
                  ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Text('Enregistrer et envoyer'),
            ),
            const SizedBox(height: 8),
            OutlinedButton(
              onPressed: () => _enregistrer(envoyer: false),
              style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
              child: const Text('Enregistrer sans envoyer (hors ligne)'),
            ),
          ]),
        ),
      ),
    );
  }
}
