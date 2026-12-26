import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/widgets/tuile_raccourci.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../providers/changement_numero_providers.dart';

/// Numéro du chauffeur dans la grille de raccourcis de l'accueil : le numéro complet en titre, et « Changer de
/// numéro ». Une demande en attente est signalée ; un appui ouvre alors son suivi.
class CarteNumero extends ConsumerWidget {
  const CarteNumero({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final telephone = ref.watch(sessionProvider).valueOrNull?.telephone;
    final enAttente = ref.watch(maDemandeNumeroProvider).valueOrNull?.ouverte ?? false;
    return TuileRaccourci(
      key: const Key('carte-numero'),
      cleBouton: const Key('bouton-changer-numero'),
      icone: Icons.phone_iphone_rounded,
      titre: telephone == null ? 'Mon numéro' : telephoneAffiche(telephone),
      // Le numéro se lit toujours en entier, même en grands caractères.
      texteEntier: true,
      sousTitre: 'Numéro de connexion',
      badge: enAttente ? const PastilleStatutPremium(texte: 'En attente', couleur: Colors.orange) : null,
      action: enAttente ? 'Suivre ma demande' : 'Changer de numéro',
      onTap: () => context.push('/chauffeur/numero'),
    );
  }
}
