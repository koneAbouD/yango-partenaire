import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/statut_inscription.dart';
import '../providers/prospection_providers.dart';
import '../widgets/pastille_inscription.dart';

/// Dossiers des prospecteurs (back-office) : file de validation, créations en cours ou en échec, tous.
class InscriptionsPage extends StatefulWidget {
  const InscriptionsPage({super.key});

  @override
  State<InscriptionsPage> createState() => _InscriptionsPageState();
}

class _InscriptionsPageState extends State<InscriptionsPage> {
  StatutInscription? _statut = StatutInscription.soumise;

  @override
  Widget build(BuildContext context) => Column(children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(28, 0, 28, 8),
          child: Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: largeurMaxGestion),
              child: Align(
                alignment: Alignment.centerLeft,
                child: FiltresGestion<StatutInscription?>(
                  options: const [
                    (StatutInscription.soumise, 'À valider'),
                    (StatutInscription.creationEnCours, 'Création Yango'),
                    (StatutInscription.echecCreation, 'Échecs'),
                    (null, 'Tous'),
                  ],
                  selection: _statut,
                  onChanged: (s) => setState(() => _statut = s),
                ),
              ),
            ),
          ),
        ),
        Expanded(child: _Liste(_statut, key: ValueKey(_statut))),
      ]);
}

class _Liste extends ConsumerWidget {
  const _Liste(this.statut, {super.key});

  final StatutInscription? statut;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final inscriptions = ref.watch(inscriptionsParStatutProvider(statut));
    final scheme = Theme.of(context).colorScheme;
    return Asynchrone(
      valeur: inscriptions,
      reessayer: () => ref.invalidate(inscriptionsParStatutProvider(statut)),
      donnees: (liste) => ContenuGestion(
        onRefresh: () => ref.refresh(inscriptionsParStatutProvider(statut).future),
        children: [
          ListeGestion(
            titre: statut == null ? 'Tous les dossiers' : statut!.libelle,
            sousTitre: liste.isEmpty ? null : '${liste.length} dossier${liste.length > 1 ? 's' : ''}',
            vide: 'Aucun dossier',
            lignes: [
              for (final d in liste)
                LigneGestion(
                  avatar: d.signauxFraude.isEmpty
                      ? AvatarInitiales(d.nomComplet)
                      : AvatarInitiales('', icone: Icons.warning_amber_rounded, couleur: scheme.errorContainer),
                  titre: d.nomComplet,
                  badge: Wrap(spacing: 6, children: [
                    if (statut == null) PastilleInscription(d.statut),
                    if (d.signauxFraude.isNotEmpty)
                      PastilleStatutPremium(texte: 'Signal : ${d.signauxFraude.join(', ')}', couleur: Colors.red),
                    if (!d.documentsComplets) const PastilleStatutPremium(texte: 'Photos manquantes', couleur: Colors.orange),
                    if (d.vehicule != null) const PastilleStatutPremium(texte: 'Avec véhicule', couleur: Colors.blueGrey),
                  ]),
                  sousTitre: '${d.telephoneMasque} · soumis le ${dateHeure(d.soumiseLe)}',
                  onTap: () => context.go('/gestion/inscriptions/${d.id}'),
                ),
            ],
          ),
        ],
      ),
    );
  }
}
