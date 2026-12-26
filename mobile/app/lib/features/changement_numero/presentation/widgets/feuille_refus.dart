import 'package:flutter/material.dart';

import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/widgets/tuile_raccourci.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/demande_numero.dart';

/// Annonce d'un changement de numéro refusé : le motif, et le numéro qui reste valable. Rend `true` si le chauffeur
/// veut refaire une demande.
Future<bool?> ouvrirFeuilleRefus(BuildContext context, DemandeNumero demande, {String? telephone}) =>
    ouvrirFeuillePremium<bool>(
      context,
      cle: const Key('feuille-refus-numero'),
      titre: 'Changement de numéro refusé',
      contenu: (feuille) {
        final scheme = Theme.of(feuille).colorScheme;
        return [
          Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
                color: scheme.errorContainer, borderRadius: BorderRadius.circular(rayonChampPremium)),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.phone_disabled_rounded, color: scheme.onErrorContainer, size: 20),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  demande.motif == null
                      ? 'Un administrateur a refusé votre demande.'
                      : 'Motif : ${demande.motif}',
                  style: TextStyle(color: scheme.onErrorContainer, height: 1.35),
                ),
              ),
            ]),
          ),
          const SizedBox(height: 12),
          GrilleTuiles(tuiles: [
            TuileRaccourci(
              texteEntier: true,
              icone: Icons.phone_iphone_rounded,
              titre: 'Votre numéro ne change pas',
              sousTitre: telephone == null
                  ? 'Continuez avec votre numéro actuel.'
                  : 'Continuez avec le ${telephoneAffiche(telephone).replaceAll(' ', '\u00A0')}.',
            ),
          ]),
          const SizedBox(height: 16),
          FilledButton(
            key: const Key('bouton-refus-compris'),
            onPressed: () => Navigator.pop(feuille, false),
            style: styleBoutonPrincipal(),
            child: contenuBouton(feuille, 'J\'ai compris', icone: Icons.check_rounded),
          ),
          const SizedBox(height: 4),
          TextButton(
            key: const Key('bouton-refaire-demande'),
            onPressed: () => Navigator.pop(feuille, true),
            child: const Text('Refaire une demande'),
          ),
        ];
      },
    );
