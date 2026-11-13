import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../domain/entities/gains.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';
import '../../../auth/presentation/providers/auth_controller.dart';

/// Tableau de bord du prospecteur (section 10) : gains, inscrits / activés / retenus, palier, dossiers à envoyer.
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
    return Scaffold(
      appBar: AppBar(title: const Text('Mes inscriptions'), actions: [
        IconButton(
          tooltip: 'Connexion et sécurité',
          icon: const Icon(Icons.shield_outlined),
          onPressed: () => context.push('/securite'),
        ),
        IconButton(
          tooltip: 'Se déconnecter',
          icon: const Icon(Icons.logout),
          onPressed: () => ref.read(authControllerProvider.notifier).deconnecter(),
        ),
      ]),
      floatingActionButton: FloatingActionButton.extended(
        key: const Key('bouton-nouvelle-inscription'),
        onPressed: () async {
          await context.push('/prospecteur/inscription');
          ref.invalidate(brouillonsProvider);
        },
        icon: const Icon(Icons.person_add_alt_1),
        label: const Text('Inscrire un chauffeur'),
      ),
      body: RefreshIndicator(
        onRefresh: () {
          ref.invalidate(brouillonsProvider);
          return ref.refresh(mesGainsProvider.future);
        },
        child: ListView(padding: const EdgeInsets.fromLTRB(16, 16, 16, 96), children: [
          if (brouillons.isNotEmpty)
            Card(
              color: Theme.of(context).colorScheme.secondaryContainer,
              child: ListTile(
                leading: const Icon(Icons.cloud_upload_outlined),
                title: Text('${brouillons.length} dossier(s) à envoyer'),
                subtitle: Text(brouillons.map((b) => b.nomComplet).join(', ')),
                trailing: FilledButton(
                  key: const Key('bouton-envoyer-brouillons'),
                  onPressed: _envoi ? null : _envoyer,
                  child: _envoi
                      ? const SizedBox.square(dimension: 16, child: CircularProgressIndicator(strokeWidth: 2))
                      : const Text('Envoyer'),
                ),
              ),
            ),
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

class _Tableau extends StatelessWidget {
  const _Tableau({required this.gains});

  final Gains gains;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Card(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('Gains estimés ce mois', style: theme.textTheme.labelLarge),
            Text(fcfa(gains.estimationDuMois),
                key: const Key('estimation-mois'),
                style: theme.textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.bold)),
            const SizedBox(height: 8),
            Text('${gains.activationsDuMois} activation(s) ce mois'
                '${gains.majorationPalier > 0 ? ' · bonus de palier +${(gains.majorationPalier * 100).round()} %' : ''}'),
            if (gains.prochainPalierA != null)
              Text('Prochain bonus à ${gains.prochainPalierA} activations', style: theme.textTheme.bodySmall),
          ]),
        ),
      ),
      const SizedBox(height: 8),
      Wrap(spacing: 8, runSpacing: 8, children: [
        _Compteur('Inscrits', gains.inscrits),
        _Compteur('En validation', gains.enValidation),
        _Compteur('Créés', gains.crees),
        _Compteur('Activés', gains.actives),
        _Compteur('Retenus', gains.retenus),
      ]),
      const SizedBox(height: 16),
      Text('Pipeline', style: theme.textTheme.titleMedium),
      if (gains.pipeline.isEmpty) const Padding(padding: EdgeInsets.all(8), child: Text('Aucun chauffeur inscrit')),
      for (final p in gains.pipeline)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [
                Expanded(child: Text(p.inscription.nomComplet, style: theme.textTheme.titleSmall)),
                PastilleInscription(p.inscription.statut),
              ]),
              if (p.inscription.motif != null) Text(p.inscription.motif!, style: theme.textTheme.bodySmall),
              if (p.inscription.chauffeurId != null) ...[
                const SizedBox(height: 8),
                _Objectif('Activation', p.coursesActivation, p.seuilActivation, p.active),
                _Objectif('Rétention', p.coursesRetention, p.seuilRetention, p.retenu),
              ],
            ]),
          ),
        ),
      const SizedBox(height: 16),
      Text('Relevés', style: theme.textTheme.titleMedium),
      if (gains.releves.isEmpty) const Padding(padding: EdgeInsets.all(8), child: Text('Aucun relevé')),
      for (final r in gains.releves)
        ExpansionTile(
          title: Text('${r.mois} · ${fcfa(r.total)}'),
          subtitle: Text(switch (r.statut) { 'PAYE' => 'Payé', 'VALIDE' => 'Validé', _ => 'Calculé' }),
          children: [for (final l in r.lignes) ListTile(dense: true, title: Text(l.libelle), trailing: Text(fcfa(l.montant)))],
        ),
    ]);
  }
}

class _Compteur extends StatelessWidget {
  const _Compteur(this.libelle, this.valeur);

  final String libelle;
  final int valeur;

  @override
  Widget build(BuildContext context) => SizedBox(
        width: 104,
        child: Card(
          child: Padding(
            padding: const EdgeInsets.all(10),
            child: Column(children: [
              Text('$valeur', style: Theme.of(context).textTheme.titleLarge),
              Text(libelle, style: Theme.of(context).textTheme.labelSmall, textAlign: TextAlign.center),
            ]),
          ),
        ),
      );
}

class _Objectif extends StatelessWidget {
  const _Objectif(this.libelle, this.courses, this.seuil, this.atteint);

  final String libelle;
  final int courses;
  final int seuil;
  final bool atteint;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(bottom: 6),
        child: Row(children: [
          SizedBox(width: 80, child: Text(libelle, style: Theme.of(context).textTheme.bodySmall)),
          Expanded(child: LinearProgressIndicator(value: atteint ? 1 : (courses / seuil).clamp(0, 1).toDouble())),
          const SizedBox(width: 8),
          Text(atteint ? 'Atteint' : '$courses / $seuil courses', style: Theme.of(context).textTheme.bodySmall),
        ]),
      );
}
