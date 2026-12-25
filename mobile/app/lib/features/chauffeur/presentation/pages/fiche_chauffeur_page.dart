import '../../../../core/error/failure.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../avance/presentation/providers/avance_providers.dart';
import '../../../avance/presentation/widgets/pastille_statut.dart';
import '../../../avance/presentation/pages/saisie_avance_page.dart';
import '../../../changement_numero/presentation/providers/changement_numero_providers.dart';
import '../../../changement_numero/presentation/widgets/dialogues_numero.dart';
import '../../../remboursement/presentation/providers/remboursement_providers.dart';
import '../../../remboursement/presentation/pages/encaissement_especes_page.dart';
import '../../../sessions_appareil/presentation/widgets/telephones_connectes.dart';
import '../../../situation/domain/entities/situation_chauffeur.dart';
import '../../../vehicule/domain/entities/vehicule.dart';
import '../../domain/entities/fiche_chauffeur.dart';
import '../../domain/entities/modification_chauffeur.dart';
import '../providers/chauffeur_providers.dart';
import '../widgets/affectation_vehicule_dialog.dart';
import 'ajout_vehicule_page.dart';
import 'modification_chauffeur_page.dart';
import 'parametres_credit_page.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

/// Fiche chauffeur : situation, historique, actions (avance, encaissement, paramètres de crédit).
class FicheChauffeurPage extends ConsumerWidget {
  const FicheChauffeurPage({super.key, required this.chauffeurId});

  final String chauffeurId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final fiche = ref.watch(ficheChauffeurProvider(chauffeurId));
    final vehicule = ref.watch(vehiculeChauffeurProvider(chauffeurId));
    final admin = ref.watch(sessionProvider).valueOrNull?.estAdmin ?? false;
    final gestionnaire = ref.watch(sessionProvider).valueOrNull?.estGestionnaire ?? false;
    void rafraichir() {
      ref.invalidate(ficheChauffeurProvider(chauffeurId));
      ref.invalidate(vehiculeChauffeurProvider(chauffeurId));
    }
    return Asynchrone(
      valeur: fiche,
      reessayer: rafraichir,
      donnees: (donnees) {
        final (c, s, h) = donnees;
        final theme = Theme.of(context);
        final scheme = theme.colorScheme;
        final avances = ListeGestion(
          titre: 'Avances',
          sousTitre: h.avances.isEmpty ? null : '${h.avances.length} au total',
          vide: 'Aucune avance',
          lignes: [
            for (final a in h.avances)
              LigneGestion(
                avatar: AvatarInitiales('', icone: Icons.bolt_rounded,
                    couleur: a.statut.ouverte ? null : scheme.surfaceContainerHigh),
                titre: '${fcfa(a.montant)} · ${date(a.demandeeLe)}',
                badge: PastilleStatut(a.statut),
                sousTitre: a.statut.ouverte ? 'Reste ${fcfa(a.resteDu)}' : a.statut.libelle,
                trailing: admin && a.statut.ouverte
                    ? IconButton(
                        tooltip: 'Remise de dette',
                        icon: const Icon(Icons.money_off),
                        onPressed: () async {
                          final motif = await demanderTexte(context,
                              titre: 'Remise de dette', libelle: 'Motif (un second administrateur devra confirmer)');
                          if (motif == null || !context.mounted) return;
                          if (await executer(context,
                              () => ref.read(avanceRepositoryProvider).annuler(a.id, motif).ouEchec(),
                              succes: 'Remise enregistrée')) {
                            rafraichir();
                          }
                        },
                      )
                    : null,
              ),
          ],
        );
        final remboursements = ListeGestion(
          titre: 'Remboursements',
          vide: 'Aucun remboursement',
          lignes: [
            for (final r in h.remboursements)
              LigneGestion(
                avatar: AvatarInitiales('', icone: Icons.south_west_rounded, couleur: Colors.green.shade100),
                titre: fcfa(r.montant),
                sousTitre: '${r.libelleCanal} · ${dateHeure(r.date)}${r.reference == null ? '' : ' · ${r.reference}'}',
              ),
          ],
        );
        return ContenuGestion(
          onRefresh: () async => rafraichir(),
          children: [
            CarteVedette(
              child: Row(children: [
                Container(
                  width: 56,
                  height: 56,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
                  child: Text(AvatarInitiales.initiales(c.nomComplet),
                      style: TextStyle(fontWeight: FontWeight.w900, fontSize: 20, color: scheme.onPrimaryContainer)),
                ),
                const SizedBox(width: 16),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(c.nomComplet,
                        style: theme.textTheme.titleLarge
                            ?.copyWith(fontWeight: FontWeight.w900, color: scheme.onPrimaryContainer)),
                    const SizedBox(height: 4),
                    Text('${c.telephone ?? ''} · Niveau ${niveau(s.niveau)} · Yango ${c.workStatusYango ?? '—'}'
                        '${c.soldeYango == null ? '' : ' · solde ${fcfa(c.soldeYango!)}'}',
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onPrimaryContainer)),
                  ]),
                ),
              ]),
            ),
            espaceGestion,
            GrilleIndicateurs(largeurMin: 190, children: [
              IndicateurGestion(icone: Icons.account_balance_wallet_outlined, libelle: 'Encours', valeur: fcfa(s.encours)),
              IndicateurGestion(icone: Icons.speed_rounded, libelle: 'Plafond', valeur: fcfa(s.plafond)),
              IndicateurGestion(icone: Icons.savings_outlined, libelle: 'Crédit disponible',
                  valeur: fcfa(s.creditDisponible)),
              IndicateurGestion(icone: Icons.hourglass_top_rounded, libelle: 'En attente', valeur: fcfa(s.enAttente)),
            ]),
            if (s.bloque) ...[
              espaceGestion,
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(14)),
                child: Row(children: [
                  Icon(Icons.block_rounded, color: scheme.onErrorContainer),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Text('Bloqué : ${s.motifsBlocage.join(' ; ')}',
                        style: TextStyle(color: scheme.onErrorContainer, fontWeight: FontWeight.w600)),
                  ),
                ]),
              ),
            ],
            espaceGestion,
            _VehiculeDuChauffeur(
              vehicule: vehicule,
              profilYango: c.yangoDriverId != null,
              affecter: () async {
                if (await affecterVehicule(context, ref.read(chauffeurRepositoryProvider),
                    chauffeur: c, actuel: vehicule.valueOrNull)) {
                  rafraichir();
                }
              },
            ),
            espaceGestion,
            Wrap(spacing: 10, runSpacing: 10, children: [
              FilledButton.icon(
                onPressed: s.bloque ? null : () => _avancePour(context, ref, c, s, rafraichir),
                icon: const Icon(Icons.bolt),
                label: const Text('Saisir une avance'),
              ),
              FilledButton.tonalIcon(
                onPressed: s.encours <= 0
                    ? null
                    : () async {
                        if (await encaisserEspeces(
                            context, ref.read(remboursementRepositoryProvider), chauffeurId, s.encours,
                            nom: c.nomComplet)) {
                          rafraichir();
                        }
                      },
                icon: const Icon(Icons.payments_outlined),
                label: const Text('Encaisser en espèces'),
              ),
              OutlinedButton.icon(
                key: const Key('bouton-vehicule-chauffeur'),
                onPressed: () async {
                  if (await ajouterVehicule(context, ref.read(chauffeurRepositoryProvider), chauffeur: c)) {
                    rafraichir();
                  }
                },
                icon: const Icon(Icons.directions_car_outlined),
                label: const Text('Nouveau véhicule'),
              ),
              if (c.yangoDriverId != null)
                OutlinedButton.icon(
                  key: const Key('bouton-modifier-fiche'),
                  onPressed: () => _modifier(context, ref, c, s, vehicule.valueOrNull, rafraichir),
                  icon: const Icon(Icons.edit_outlined),
                  label: const Text('Modifier'),
                ),
              if (gestionnaire && c.yangoDriverId != null)
                OutlinedButton.icon(
                  key: const Key('bouton-numero-chauffeur'),
                  onPressed: () async {
                    if (await demanderNumeroPour(context, ref.read(changementNumeroRepositoryProvider),
                        chauffeurId: chauffeurId, nom: c.nomComplet, actuel: c.telephone)) {
                      ref.invalidate(numerosAVerifierProvider);
                      if (context.mounted) context.go('/gestion/numeros');
                    }
                  },
                  icon: const Icon(Icons.phone_iphone_rounded),
                  label: const Text('Changer de numéro'),
                ),
              if (admin)
                OutlinedButton.icon(
                  onPressed: () => _parametresCredit(context, ref, c, s, rafraichir),
                  icon: const Icon(Icons.tune),
                  label: const Text('Paramètres de crédit'),
                ),
            ]),
            espaceGestion,
            LayoutBuilder(
              builder: (context, contraintes) => contraintes.maxWidth < 900
                  ? Column(children: [avances, espaceGestion, remboursements])
                  : Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Expanded(child: avances),
                      const SizedBox(width: 18),
                      Expanded(child: remboursements),
                    ]),
            ),
            if (c.telephone != null) ...[
              espaceGestion,
              TelephonesConnectes(telephone: c.telephone!),
            ],
          ],
        );
      },
    );
  }

  Future<void> _avancePour(BuildContext context, WidgetRef ref, FicheChauffeur c, SituationChauffeur s,
      VoidCallback rafraichir) async {
    if (await saisirAvance(context, ref.read(avanceRepositoryProvider), chauffeurId, s, nom: c.nomComplet)) {
      rafraichir();
    }
  }

  /// Modification de l'identité : permis et dates lus chez Yango pour préremplir (lecture tracée, ADR 0032) ; si la
  /// lecture échoue, le formulaire s'ouvre quand même, champs du permis vides = inchangés.
  Future<void> _modifier(BuildContext context, WidgetRef ref, FicheChauffeur c, SituationChauffeur s, Vehicule? v,
      VoidCallback rafraichir) async {
    final depot = ref.read(chauffeurRepositoryProvider);
    final lu = await depot.identite(chauffeurId);
    if (!context.mounted) return;
    final identite = lu.getOrElse((_) => const IdentiteChauffeur());
    final echec = lu.match((f) => f.message, (_) => null);
    if (await modifierChauffeur(
      context,
      actuelle: IdentiteModifiable(
        prenom: identite.prenom ?? c.prenom,
        nom: identite.nom ?? c.nom,
        telephone: c.telephone ?? identite.telephone,
        numeroPermis: identite.numeroPermis,
        permisDelivreLe: identite.permisDelivreLe,
        permisExpireLe: identite.permisExpireLe,
        dateNaissance: identite.dateNaissance,
      ),
      enregistrer: (m) => depot.modifier(chauffeurId, m),
      telephoneModifiable: false,
      nonModifiables: [
        ('Téléphone', telephoneAffiche(c.telephone), '« Changer de numéro » sur la fiche'),
        ('Identifiant Yango', c.yangoDriverId ?? '—', null),
        ('Statut chez Yango', c.workStatusYango ?? '—', 'Dans le Control room de Yango'),
        ('Niveau', niveau(s.niveau), 'Calculé chaque mois'),
        ('Véhicule', v == null ? 'Aucun' : [v.immatriculation, v.libelle].whereType<String>().join(' · '),
            '« Changer de véhicule » sur la fiche'),
        if (identite.permisPays != null) ('Pays du permis', identite.permisPays!.toUpperCase(), null),
      ],
      note: [
        if (echec != null) 'Permis non lu ($echec) : champs du permis vides = inchangés.',
        'Modifié chez Yango puis ici.',
      ].join(' '),
    )) {
      rafraichir();
    }
  }

  Future<void> _parametresCredit(BuildContext context, WidgetRef ref, FicheChauffeur c, SituationChauffeur s,
      VoidCallback rafraichir) async {
    if (await modifierParametresCredit(context, ref.read(chauffeurRepositoryProvider), c,
        plafondActuel: s.plafond, niveauLibelle: niveau(s.niveau))) {
      rafraichir();
    }
  }
}

/// Véhicule lié chez Yango et action « Affecter un véhicule » / « Changer de véhicule » (ADR 0030).
class _VehiculeDuChauffeur extends StatelessWidget {
  const _VehiculeDuChauffeur({required this.vehicule, required this.profilYango, required this.affecter});

  final AsyncValue<Vehicule?> vehicule;
  final bool profilYango;
  final VoidCallback affecter;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final v = vehicule.valueOrNull;
    final (titre, detail) = switch (vehicule) {
      AsyncData(value: final v?) => (v.immatriculation ?? 'Sans plaque', v.libelle),
      AsyncData() => ('Aucun véhicule', profilYango ? 'Aucun véhicule lié chez Yango' : 'Profil Yango pas encore créé'),
      AsyncError() => ('Véhicule indisponible', 'Impossible de lire le véhicule du chauffeur'),
      _ => ('Véhicule…', null),
    };
    return Container(
      padding: const EdgeInsets.fromLTRB(16, 12, 12, 12),
      decoration: BoxDecoration(color: scheme.surfaceContainerLow, borderRadius: BorderRadius.circular(16)),
      child: Wrap(
        spacing: 12,
        runSpacing: 10,
        alignment: WrapAlignment.spaceBetween,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          Row(mainAxisSize: MainAxisSize.min, children: [
            Icon(Icons.directions_car_rounded, color: scheme.primary),
            const SizedBox(width: 12),
            Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
              Text(titre, key: const Key('vehicule-fiche'),
                  style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
              if (detail != null)
                Text(detail, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
            ]),
          ]),
          FilledButton.tonalIcon(
            key: const Key('bouton-affecter-vehicule'),
            onPressed: profilYango && vehicule.hasValue ? affecter : null,
            icon: Icon(v == null ? Icons.add_road_rounded : Icons.swap_horiz_rounded),
            label: Text(v == null ? 'Affecter un véhicule' : 'Changer de véhicule'),
          ),
        ],
      ),
    );
  }
}
