import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/tuile_raccourci.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/vehicule.dart';
import '../providers/vehicule_providers.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

/// Changement de véhicule (ADR 0016) : le chauffeur saisit la plaque d'un véhicule du parc ; l'ancien est
/// détaché chez Yango, puis le nouveau lié.
class ChangementVehiculePage extends ConsumerStatefulWidget {
  const ChangementVehiculePage({super.key});

  @override
  ConsumerState<ChangementVehiculePage> createState() => _ChangementVehiculePageState();
}

class _ChangementVehiculePageState extends ConsumerState<ChangementVehiculePage> {
  final _plaque = TextEditingController();
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    _plaque.dispose();
    super.dispose();
  }

  Future<void> _changer(Vehicule? actuel) async {
    final plaque = Saisies.normaliserPlaque(_plaque.text);
    if (plaque.isEmpty) {
      setState(() => _erreur = 'Saisissez la plaque du véhicule.');
      return;
    }
    final invalide = Saisies.validerPlaque(plaque);
    if (invalide != null) {
      setState(() => _erreur = invalide);
      return;
    }
    // Clavier fermé : la feuille a toute la place.
    FocusScope.of(context).unfocus();
    final confirme = await _confirmer(actuel, plaque);
    if (confirme != true || !mounted) return;
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    final resultat = await ref.read(vehiculeRepositoryProvider).changer(plaque);
    if (!mounted) return;
    resultat.match(
      (echec) => setState(() {
        _envoi = false;
        _erreur = echec.message;
      }),
      (nouveau) {
        ref.invalidate(monVehiculeProvider);
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(
              'Véhicule changé : ${[nouveau.libelle, nouveau.immatriculation].whereType<String>().join(' — ')}',
            ),
          ),
        );
        context.pop();
      },
    );
  }

  /// Ce qui est retiré et ce qui est ajouté, plaque contre plaque : une erreur de saisie se voit avant d'envoyer.
  Future<bool?> _confirmer(Vehicule? actuel, String plaque) => ouvrirFeuillePremium<bool>(
        context,
        cle: const Key('feuille-changer-vehicule'),
        titre: 'Changer de véhicule',
        contenu: (feuille) => [
          GrilleTuiles(tuiles: [
            if (actuel != null)
              TuileRaccourci(
                texteEntier: true,
                icone: Icons.directions_car_outlined,
                titre: 'Retiré',
                sousTitre: actuel.libelle ?? 'Véhicule actuel',
                attenue: true,
                pied: actuel.immatriculation == null ? null : _Plaque(actuel.immatriculation!, attenue: true),
              ),
            TuileRaccourci(
              texteEntier: true,
              icone: Icons.directions_car_rounded,
              titre: 'Ajouté',
              sousTitre: 'Nouveau véhicule',
              pied: _Plaque(plaque),
            ),
          ]),
          const SizedBox(height: 16),
          FilledButton(
            key: const Key('bouton-confirmer-vehicule'),
            onPressed: () => Navigator.pop(feuille, true),
            style: styleBoutonPrincipal(),
            child: contenuBouton(feuille, 'Confirmer', icone: Icons.check_rounded),
          ),
          const SizedBox(height: 4),
          TextButton(onPressed: () => Navigator.pop(feuille, false), child: const Text('Annuler')),
        ],
      );

  @override
  Widget build(BuildContext context) {
    final actuel = ref.watch(monVehiculeProvider).valueOrNull;
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de véhicule'),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
        children: [
          if (actuel != null) ...[
            const TitreSection('Véhicule actuel'),
            CartePremium(
              child: Row(children: [
                const PastilleIcone(Icons.directions_car_rounded, taille: 48),
                const SizedBox(width: 14),
                Expanded(
                  child: Text(
                    actuel.libelle ?? 'Mon véhicule',
                    style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700),
                  ),
                ),
                if (actuel.immatriculation != null) _Plaque(actuel.immatriculation!),
              ]),
            ),
            const SizedBox(height: 22),
          ],
          const TitreSection('Nouveau véhicule'),
          CartePremium(
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              Text(
                'Saisissez la plaque d\'immatriculation du véhicule du parc que vous allez conduire.',
                style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
              ),
              const SizedBox(height: 14),
              TextField(
                key: const Key('champ-plaque'),
                controller: _plaque,
                autofocus: true,
                textAlign: TextAlign.center,
                textCapitalization: TextCapitalization.characters,
                inputFormatters: Saisies.plaque,
                style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 3),
                decoration: decorationChampPremium(
                  context,
                  hint: 'AB123AB01',
                  erreur: _erreur,
                  aide: _erreur == null ? Saisies.messagePlaque : null,
                ),
                onSubmitted: (_) => _envoi ? null : _changer(actuel),
              ),
            ]),
          ),
          const SizedBox(height: 14),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Icon(Icons.info_outline_rounded, size: 18, color: scheme.onSurfaceVariant),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                'Votre véhicule actuel est d\'abord retiré de votre compte Yango, puis le nouveau y est lié.',
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
              ),
            ),
          ]),
          const SizedBox(height: 24),
          FilledButton(
            key: const Key('bouton-changer-vehicule'),
            onPressed: _envoi ? null : () => _changer(actuel),
            style: styleBoutonPrincipal(),
            child: contenuBouton(context, 'Changer de véhicule', icone: Icons.swap_horiz_rounded, occupe: _envoi),
          ),
        ],
      ),
    );
  }
}

/// Plaque d'immatriculation dessinée comme une vraie : cadre foncé, fond blanc, chiffres espacés.
class _Plaque extends StatelessWidget {
  const _Plaque(this.texte, {this.attenue = false});

  final String texte;

  /// Véhicule que l'on quitte.
  final bool attenue;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final encre = attenue ? scheme.onSurface.withValues(alpha: 0.45) : scheme.onSurface;
    return Container(
      constraints: const BoxConstraints(maxWidth: 150),
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: encre, width: 1.5),
      ),
      // Grands caractères : la plaque se réduit plutôt que de pousser le reste.
      child: FittedBox(
        fit: BoxFit.scaleDown,
        child: Text(
          texte,
          style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1.5, color: encre),
        ),
      ),
    );
  }
}
