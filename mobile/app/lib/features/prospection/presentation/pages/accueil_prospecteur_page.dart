import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../auth/domain/entities/nom_salutation.dart';
import '../../domain/entities/gains.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';
import '../../../validation_connexion/presentation/providers/validation_connexion_providers.dart';
import '../../../validation_connexion/presentation/widgets/bandeau_connexions_a_valider.dart';

/// Tableau de bord du prospecteur (section 10), dans le style de l'accueil chauffeur : gains du mois en vedette
/// avec la progression vers le prochain bonus, compteurs, chauffeurs inscrits et relevés. L'inscription reste un
/// bouton flottant : elle fonctionne hors ligne, même si les gains ne se chargent pas. Couleurs tirées du thème
/// (graine jaune Yango).
class AccueilProspecteurPage extends ConsumerStatefulWidget {
  const AccueilProspecteurPage({super.key});

  @override
  ConsumerState<AccueilProspecteurPage> createState() => _AccueilProspecteurPageState();
}

class _AccueilProspecteurPageState extends ConsumerState<AccueilProspecteurPage> {
  bool _envoi = false;

  Future<void> _envoyer() async {
    setState(() => _envoi = true);
    final bilan = await ref.read(envoyerBrouillonsProvider).executer();
    if (!mounted) return;
    setState(() => _envoi = false);
    ref.invalidate(brouillonsProvider);
    ref.invalidate(mesGainsProvider);
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(
      content: Text(bilan.enAttente == 0
          ? '${bilan.envoyes} dossier(s) envoyé(s)'
          : '${bilan.envoyes} envoyé(s), ${bilan.enAttente} en attente : ${bilan.erreurs.first}'),
    ));
  }

  @override
  Widget build(BuildContext context) {
    final gains = ref.watch(mesGainsProvider);
    final brouillons = ref.watch(brouillonsProvider).valueOrNull ?? const [];
    final session = ref.watch(sessionProvider).valueOrNull;
    final nom = session?.salutation ?? salutationNomComplet(session?.nom ?? '');
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppHeader(
        title: '',
        showBack: false,
        leading: AppHeaderAction(
          key: const Key('entete-menu'),
          icon: Icons.menu_rounded,
          tooltip: 'Menu',
          onTap: () => context.push('/reglages'),
        ),
      ),
      floatingActionButton: FloatingActionButton.extended(
        key: const Key('bouton-nouvelle-inscription'),
        onPressed: () async {
          await context.push('/prospecteur/inscription');
          ref.invalidate(brouillonsProvider);
        },
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18)),
        elevation: 2,
        highlightElevation: 4,
        backgroundColor: theme.colorScheme.primary,
        foregroundColor: theme.colorScheme.onPrimary,
        icon: const Icon(Icons.person_add_alt_1_rounded),
        label: const Text('Inscrire un chauffeur', style: TextStyle(fontWeight: FontWeight.w700)),
      ),
      body: RefreshIndicator(
        onRefresh: () {
          ref.invalidate(brouillonsProvider);
          ref.invalidate(connexionsAValiderProvider(false));
          return ref.refresh(mesGainsProvider.future);
        },
        child: ListView(padding: const EdgeInsets.fromLTRB(16, 4, 16, 104), children: [
          Text(
            nom.isEmpty ? 'Bonjour' : 'Bonjour $nom',
            style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.5),
          ),
          const SizedBox(height: 4),
          Text(
            'Vos inscriptions de chauffeurs Yango',
            style: theme.textTheme.bodyMedium?.copyWith(color: theme.colorScheme.onSurfaceVariant),
          ),
          const SizedBox(height: 18),
          // Connexions de ses chauffeurs sur un nouveau téléphone, à valider (ADR 0017).
          const BandeauConnexionsAValider(),
          if (brouillons.isNotEmpty) ...[
            _CarteBrouillons(
              nombre: brouillons.length,
              noms: brouillons.map((b) => b.nomComplet).join(', '),
              envoi: _envoi,
              onEnvoyer: _envoyer,
            ),
            const SizedBox(height: 12),
          ],
          Asynchrone(
            valeur: gains,
            reessayer: () => ref.invalidate(mesGainsProvider),
            donnees: (g) => _Tableau(gains: g),
          ),
        ]),
      ),
    );
  }
}

/// Dossiers saisis hors ligne, pas encore envoyés.
class _CarteBrouillons extends StatelessWidget {
  const _CarteBrouillons({required this.nombre, required this.noms, required this.envoi, required this.onEnvoyer});

  final int nombre;
  final String noms;
  final bool envoi;
  final VoidCallback onEnvoyer;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      padding: const EdgeInsets.fromLTRB(14, 12, 12, 12),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLowest,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: scheme.primary.withValues(alpha: 0.35)),
      ),
      child: Row(children: [
        Container(
          width: 40,
          height: 40,
          decoration: BoxDecoration(color: scheme.primaryContainer, borderRadius: BorderRadius.circular(12)),
          child: Icon(Icons.cloud_upload_outlined, size: 21, color: scheme.onPrimaryContainer),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('$nombre dossier(s) à envoyer',
                style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
            Text(noms,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
          ]),
        ),
        const SizedBox(width: 8),
        FilledButton(
          key: const Key('bouton-envoyer-brouillons'),
          onPressed: envoi ? null : onEnvoyer,
          style: FilledButton.styleFrom(shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12))),
          child: envoi
              ? const SizedBox.square(dimension: 16, child: CircularProgressIndicator(strokeWidth: 2))
              : const Text('Envoyer'),
        ),
      ]),
    );
  }
}

class _Tableau extends StatelessWidget {
  const _Tableau({required this.gains});

  final Gains gains;

  @override
  Widget build(BuildContext context) => Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        _CarteGains(gains: gains),
        const SizedBox(height: 12),
        _CarteCompteurs(gains: gains),
        const SizedBox(height: 22),
        const _TitreSection('Mes chauffeurs'),
        if (gains.pipeline.isEmpty)
          const _Vide(icone: Icons.group_add_outlined, texte: 'Aucun chauffeur inscrit pour le moment')
        else
          for (final p in gains.pipeline) ...[_CarteProgression(progression: p), const SizedBox(height: 10)],
        const SizedBox(height: 12),
        const _TitreSection('Relevés'),
        if (gains.releves.isEmpty)
          const _Vide(icone: Icons.receipt_long_outlined, texte: 'Aucun relevé pour le moment')
        else
          _CarteReleves(releves: gains.releves),
      ]);
}

/// Carte vedette, jaune Yango : gains estimés du mois et progression vers le prochain bonus de palier.
class _CarteGains extends StatelessWidget {
  const _CarteGains({required this.gains});

  final Gains gains;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final encre = scheme.onPrimaryContainer;
    final palier = gains.prochainPalierA;
    final bonus = gains.majorationPalier > 0 ? ' · bonus de palier +${(gains.majorationPalier * 100).round()} %' : '';
    return Container(
      padding: const EdgeInsets.fromLTRB(18, 18, 18, 18),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(24),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [scheme.primaryContainer, Color.lerp(scheme.primaryContainer, scheme.surfaceContainerLowest, 0.45)!],
        ),
        border: Border.all(color: scheme.primary.withValues(alpha: 0.12)),
        boxShadow: [
          BoxShadow(color: scheme.primary.withValues(alpha: 0.08), blurRadius: 20, offset: const Offset(0, 6)),
        ],
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text('Gains estimés ce mois', style: theme.textTheme.labelLarge?.copyWith(color: encre)),
        const SizedBox(height: 2),
        Text(
          fcfa(gains.estimationDuMois),
          key: const Key('estimation-mois'),
          style: theme.textTheme.headlineLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -1, color: encre),
        ),
        const SizedBox(height: 4),
        Text('${gains.activationsDuMois} activation(s) ce mois$bonus',
            style: theme.textTheme.bodyMedium?.copyWith(color: encre, fontWeight: FontWeight.w600)),
        if (palier != null) ...[
          const SizedBox(height: 14),
          ClipRRect(
            borderRadius: BorderRadius.circular(8),
            child: LinearProgressIndicator(
              value: palier == 0 ? 1 : (gains.activationsDuMois / palier).clamp(0, 1).toDouble(),
              minHeight: 8,
              color: scheme.primary,
              backgroundColor: scheme.surfaceContainerLowest.withValues(alpha: 0.7),
            ),
          ),
          const SizedBox(height: 8),
          Text('Prochain bonus à $palier activations',
              style: theme.textTheme.bodySmall?.copyWith(color: encre.withValues(alpha: 0.85))),
        ],
      ]),
    );
  }
}

/// Les cinq compteurs dans une seule carte, séparés par de fins filets.
class _CarteCompteurs extends StatelessWidget {
  const _CarteCompteurs({required this.gains});

  final Gains gains;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final compteurs = [
      ('Inscrits', gains.inscrits),
      ('En validation', gains.enValidation),
      ('Créés', gains.crees),
      ('Activés', gains.actives),
      ('Retenus', gains.retenus),
    ];
    return Container(
      padding: const EdgeInsets.symmetric(vertical: 14, horizontal: 4),
      decoration: _carte(scheme),
      child: IntrinsicHeight(
        child: Row(children: [
          for (var i = 0; i < compteurs.length; i++) ...[
            if (i > 0) VerticalDivider(width: 1, thickness: 1, color: scheme.outlineVariant.withValues(alpha: 0.5)),
            Expanded(child: _Compteur(compteurs[i].$1, compteurs[i].$2)),
          ],
        ]),
      ),
    );
  }
}

class _Compteur extends StatelessWidget {
  const _Compteur(this.libelle, this.valeur);

  final String libelle;
  final int valeur;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(mainAxisSize: MainAxisSize.min, children: [
      Text('$valeur', style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800)),
      const SizedBox(height: 2),
      Text(
        libelle,
        textAlign: TextAlign.center,
        maxLines: 2,
        style: theme.textTheme.labelSmall?.copyWith(color: theme.colorScheme.onSurfaceVariant, height: 1.2),
      ),
    ]);
  }
}

/// Un chauffeur inscrit : statut, motif éventuel et objectifs d'activation et de rétention.
class _CarteProgression extends StatelessWidget {
  const _CarteProgression({required this.progression});

  final Progression progression;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final inscription = progression.inscription;
    final nom = inscription.nomComplet;
    // Toucher la carte ouvre le profil du chauffeur : véhicule à affecter ou à ajouter (ADR 0024).
    return Material(
      color: Colors.transparent,
      child: Ink(
        decoration: _carte(scheme),
        child: InkWell(
          key: Key('chauffeur-${inscription.id}'),
          borderRadius: BorderRadius.circular(20),
          // L'inscription accompagne la navigation : le profil affiche son en-tête sans attendre l'API.
          onTap: () => context.push('/prospecteur/chauffeurs/${inscription.id}', extra: inscription),
          child: Padding(
      padding: const EdgeInsets.all(14),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          Hero(
            tag: 'avatar-chauffeur-${inscription.id}',
            child: CircleAvatar(
              radius: 18,
              backgroundColor: scheme.primaryContainer,
              child: Text(nom.isEmpty ? '?' : nom.characters.first.toUpperCase(),
                  style: TextStyle(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Text(nom,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
          ),
          const SizedBox(width: 8),
          PastilleInscription(inscription.statut),
          Icon(Icons.chevron_right_rounded, color: scheme.outline),
        ]),
        if (inscription.motif != null) ...[
          const SizedBox(height: 8),
          Text(inscription.motif!, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        ],
        if (inscription.chauffeurId != null) ...[
          const SizedBox(height: 12),
          _Objectif('Activation', progression.coursesActivation, progression.seuilActivation, progression.active),
          const SizedBox(height: 8),
          _Objectif('Rétention', progression.coursesRetention, progression.seuilRetention, progression.retenu),
        ],
      ]),
          ),
        ),
      ),
    );
  }
}

class _Objectif extends StatelessWidget {
  const _Objectif(this.libelle, this.courses, this.seuil, this.atteint);

  final String libelle;
  final int courses;
  final int seuil;
  final bool atteint;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final valeur = atteint ? 1.0 : (seuil == 0 ? 0.0 : (courses / seuil).clamp(0, 1).toDouble());
    return Row(children: [
      SizedBox(
        width: 76,
        child: Text(libelle, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
      ),
      Expanded(
        child: ClipRRect(
          borderRadius: BorderRadius.circular(6),
          child: LinearProgressIndicator(
            value: valeur,
            minHeight: 6,
            color: atteint ? Colors.green.shade600 : scheme.primary,
            backgroundColor: scheme.surfaceContainerHigh,
          ),
        ),
      ),
      const SizedBox(width: 10),
      Text(
        atteint ? 'Atteint' : '$courses / $seuil courses',
        style: theme.textTheme.bodySmall?.copyWith(fontWeight: FontWeight.w600),
      ),
    ]);
  }
}

/// Relevés mensuels repliables, dans une seule carte.
class _CarteReleves extends StatelessWidget {
  const _CarteReleves({required this.releves});

  final List<Releve> releves;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      decoration: _carte(scheme),
      clipBehavior: Clip.antiAlias,
      child: Theme(
        // Pas de filets propres aux tuiles dépliées : la carte les encadre déjà.
        data: theme.copyWith(dividerColor: Colors.transparent),
        child: Column(children: [
          for (var i = 0; i < releves.length; i++) ...[
            if (i > 0) Divider(height: 1, indent: 16, endIndent: 16, color: scheme.outlineVariant.withValues(alpha: 0.5)),
            ExpansionTile(
              leading: Icon(Icons.receipt_long_outlined, color: scheme.onPrimaryContainer),
              title: Text('${releves[i].mois} · ${fcfa(releves[i].total)}',
                  style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
              subtitle: Text(switch (releves[i].statut) { 'PAYE' => 'Payé', 'VALIDE' => 'Validé', _ => 'Calculé' }),
              children: [
                for (final l in releves[i].lignes)
                  ListTile(dense: true, title: Text(l.libelle), trailing: Text(fcfa(l.montant))),
              ],
            ),
          ],
        ]),
      ),
    );
  }
}

class _TitreSection extends StatelessWidget {
  const _TitreSection(this.texte);

  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 0, 4, 10),
      child: Text(
        texte.toUpperCase(),
        style: theme.textTheme.labelMedium?.copyWith(
          letterSpacing: 1.1,
          fontWeight: FontWeight.w700,
          color: theme.colorScheme.onSurfaceVariant,
        ),
      ),
    );
  }
}

/// État vide d'une section : une invitation discrète plutôt qu'une ligne nue.
class _Vide extends StatelessWidget {
  const _Vide({required this.icone, required this.texte});

  final IconData icone;
  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 18),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerLow,
        borderRadius: BorderRadius.circular(18),
      ),
      child: Row(children: [
        Icon(icone, color: scheme.onSurfaceVariant),
        const SizedBox(width: 12),
        Expanded(child: Text(texte, style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant))),
      ]),
    );
  }
}

BoxDecoration _carte(ColorScheme scheme) => BoxDecoration(
      color: scheme.surfaceContainerLowest,
      borderRadius: BorderRadius.circular(20),
      border: Border.all(color: scheme.outlineVariant.withValues(alpha: 0.45)),
    );
