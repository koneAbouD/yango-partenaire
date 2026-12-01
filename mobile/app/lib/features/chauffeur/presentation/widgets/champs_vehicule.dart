import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/dialogue_gestion.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../prospection/domain/entities/vehicule_apporte.dart';
import '../../../vehicule/domain/entities/catalogue_vehicules.dart';

/// État d'une saisie de véhicule (marque, modèle, année, plaque, couleur, boîte), partagé par les fenêtres
/// « Ajouter un chauffeur » et « Ajouter un véhicule ».
class SaisieVehicule {
  /// Marque et modèle choisis dans [CatalogueVehicules] (libellés de Yango).
  String? marque;
  String? modele;

  /// Marque et modèle lus chez Yango absents du catalogue : proposés en plus pour ne pas les perdre.
  String? _marqueHorsCatalogue;
  String? _modeleHorsCatalogue;
  String? _marqueInitiale;

  final annee = TextEditingController();
  final plaque = TextEditingController();
  CouleurVehicule? couleur;
  BoiteVitesses? boite;

  void liberer() {
    for (final c in [annee, plaque]) {
      c.dispose();
    }
  }

  /// Préremplit la marque et le modèle d'un véhicule existant, ramenés au libellé du catalogue s'il y figure.
  void prendre({String? marque, String? modele}) {
    final m = CatalogueVehicules.marqueConnue(marque);
    this.marque = m ?? _vide(marque);
    _marqueHorsCatalogue = m == null ? this.marque : null;
    _marqueInitiale = this.marque;
    final mo = CatalogueVehicules.modeleConnu(this.marque, modele);
    this.modele = mo ?? _vide(modele);
    _modeleHorsCatalogue = mo == null ? this.modele : null;
  }

  static String? _vide(String? v) => v == null || v.trim().isEmpty ? null : v.trim();

  List<String> get marquesProposees => CatalogueVehicules.marques(courante: _marqueHorsCatalogue);

  /// Le modèle hors catalogue n'est proposé qu'avec la marque d'origine.
  List<String> get modelesProposes =>
      CatalogueVehicules.modeles(marque, courant: marque == _marqueInitiale ? _modeleHorsCatalogue : null);

  /// Nouvelle marque : le modèle repart de zéro s'il n'existe pas chez elle.
  void choisirMarque(String? m) {
    if (m == marque) return;
    marque = m;
    if (!modelesProposes.contains(modele)) modele = null;
  }

  static String? validerAnnee(String? v) {
    final a = int.tryParse((v ?? '').trim());
    final max = DateTime.now().year + 1;
    if (a == null) return 'Année sur 4 chiffres';
    return a < 1990 || a > max ? 'Entre 1990 et $max' : null;
  }

  /// Le véhicule saisi, ou `null` si un champ manque (les champs texte se valident par le formulaire).
  VehiculeApporte? lire() {
    if (couleur == null || boite == null || marque == null || modele == null) return null;
    final a = int.tryParse(annee.text.trim());
    if (a == null) return null;
    return VehiculeApporte(
      marque: marque!,
      modele: modele!,
      annee: a,
      couleur: couleur!,
      immatriculation: Saisies.normaliserPlaque(plaque.text),
      boite: boite!,
    );
  }
}

/// Champs d'un véhicule, à placer dans un `Form`. [tente] : afficher les choix manquants (couleur, boîte).
class ChampsVehicule extends StatelessWidget {
  const ChampsVehicule({super.key, required this.saisie, required this.tente, required this.onChanged});

  final SaisieVehicule saisie;
  final bool tente;
  final VoidCallback onChanged;

  static const _teintes = {
    CouleurVehicule.blanc: Colors.white,
    CouleurVehicule.noir: Color(0xFF1F1F1F),
    CouleurVehicule.gris: Color(0xFF9E9E9E),
    CouleurVehicule.beige: Color(0xFFE6D5B0),
    CouleurVehicule.jaune: Colors.amber,
    CouleurVehicule.orange: Colors.orange,
    CouleurVehicule.rouge: Color(0xFFD32F2F),
    CouleurVehicule.rose: Color(0xFFF06292),
    CouleurVehicule.violet: Colors.purple,
    CouleurVehicule.bleu: Color(0xFF1565C0),
    CouleurVehicule.bleuClair: Color(0xFF4FC3F7),
    CouleurVehicule.vert: Color(0xFF388E3C),
    CouleurVehicule.marron: Colors.brown,
  };

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    InputDecoration deco(String libelle, {String? hint, IconData? icone}) =>
        decorationChampPremium(context, hint: hint, icone: icone).copyWith(labelText: libelle);
    Text libelle(String texte, bool manquant) => Text(manquant ? '$texte — à choisir' : texte,
        style: theme.textTheme.labelLarge
            ?.copyWith(fontWeight: FontWeight.w700, color: manquant ? scheme.error : scheme.onSurfaceVariant));
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Expanded(
          child: DropdownButtonFormField<String>(
            key: const Key('vehicule-marque'),
            initialValue: saisie.marque,
            isExpanded: true,
            menuMaxHeight: 360,
            decoration: deco('Marque', hint: 'Choisir'),
            items: [
              for (final m in saisie.marquesProposees)
                DropdownMenuItem(value: m, child: Text(m, overflow: TextOverflow.ellipsis)),
            ],
            validator: (v) => v == null ? 'Choisir la marque' : null,
            onChanged: (m) {
              saisie.choisirMarque(m);
              onChanged();
            },
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          // La liste dépend de la marque : un nouveau champ à chaque marque, qui repart de sa sélection.
          child: KeyedSubtree(
            key: ValueKey('modeles-${saisie.marque}'),
            child: DropdownButtonFormField<String>(
              key: const Key('vehicule-modele'),
              initialValue: saisie.modele,
              isExpanded: true,
              menuMaxHeight: 360,
              decoration: deco('Modèle', hint: saisie.marque == null ? 'Marque d\'abord' : 'Choisir'),
              items: [
                for (final m in saisie.modelesProposes)
                  DropdownMenuItem(value: m, child: Text(m, overflow: TextOverflow.ellipsis)),
              ],
              validator: (v) => v == null ? 'Choisir le modèle' : null,
              onChanged: saisie.marque == null
                  ? null
                  : (m) {
                      saisie.modele = m;
                      onChanged();
                    },
            ),
          ),
        ),
      ]),
      const SizedBox(height: 12),
      Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        SizedBox(
          width: 130,
          child: TextFormField(
            key: const Key('vehicule-annee'),
            controller: saisie.annee,
            keyboardType: TextInputType.number,
            inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(4)],
            decoration: deco('Année', hint: '2019'),
            validator: SaisieVehicule.validerAnnee,
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: TextFormField(
            key: const Key('vehicule-plaque'),
            controller: saisie.plaque,
            textCapitalization: TextCapitalization.characters,
            inputFormatters: Saisies.plaque,
            style: const TextStyle(fontWeight: FontWeight.w800, letterSpacing: 1.5),
            decoration: deco('Plaque', hint: 'AB123AB01', icone: Icons.pin_outlined),
            validator: Saisies.validerPlaque,
          ),
        ),
      ]),
      const SizedBox(height: 14),
      libelle('Couleur', tente && saisie.couleur == null),
      const SizedBox(height: 8),
      Wrap(spacing: 8, runSpacing: 8, children: [
        for (final c in CouleurVehicule.values)
          ChoiceChip(
            key: Key('vehicule-couleur-${c.code}'),
            avatar: CircleAvatar(
                backgroundColor: _teintes[c],
                child: Container(
                    decoration: BoxDecoration(
                        shape: BoxShape.circle, border: Border.all(color: Colors.black.withValues(alpha: 0.15))))),
            label: Text(c.libelle),
            selected: saisie.couleur == c,
            showCheckmark: false,
            selectedColor: scheme.primaryContainer,
            backgroundColor: scheme.surfaceContainerLow,
            side: BorderSide(
                color: saisie.couleur == c ? scheme.primary : scheme.outlineVariant.withValues(alpha: 0.6)),
            shape: const StadiumBorder(),
            onSelected: (_) {
              saisie.couleur = c;
              onChanged();
            },
          ),
      ]),
      const SizedBox(height: 14),
      libelle('Boîte de vitesses', tente && saisie.boite == null),
      const SizedBox(height: 8),
      ChoixPastilles<BoiteVitesses?>(
        options: [for (final b in BoiteVitesses.values) (b, b.libelle)],
        selection: saisie.boite,
        onChanged: (b) {
          saisie.boite = b;
          onChanged();
        },
      ),
    ]);
  }
}
