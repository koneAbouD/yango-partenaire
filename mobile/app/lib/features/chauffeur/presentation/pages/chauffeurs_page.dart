import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/utils/saisies.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/gestion_ui.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../providers/chauffeur_providers.dart';
import '../widgets/ajout_chauffeur_dialog.dart';

/// Recherche des chauffeurs du parc (back-office).
class ChauffeursPage extends ConsumerStatefulWidget {
  const ChauffeursPage({super.key});

  @override
  ConsumerState<ChauffeursPage> createState() => _ChauffeursPageState();
}

class _ChauffeursPageState extends ConsumerState<ChauffeursPage> {
  String _recherche = '';
  final _champ = TextEditingController();

  @override
  void dispose() {
    _champ.dispose();
    super.dispose();
  }

  static (String, MaterialColor) _statutYango(String? statut) => switch (statut) {
        'working' => ('En activité', Colors.green),
        'not_working' => ('Inactif', Colors.grey),
        'fired' => ('Licencié', Colors.red),
        null => ('Statut inconnu', Colors.grey),
        _ => (statut, Colors.blueGrey),
      };

  bool get _peutAjouter {
    final s = ref.watch(sessionProvider).valueOrNull;
    return (s?.estAdmin ?? false) || (s?.roles.contains('GESTIONNAIRE') ?? false);
  }

  @override
  Widget build(BuildContext context) {
    final resultats = ref.watch(rechercheChauffeursProvider(_recherche));
    return ContenuGestion(
      onRefresh: () => ref.refresh(rechercheChauffeursProvider(_recherche).future),
      children: [
        TextField(
          controller: _champ,
          decoration: decorationChampPremium(context, hint: 'Rechercher par nom ou téléphone', icone: Icons.search_rounded,
              suffixe: _recherche.isEmpty
                  ? null
                  : IconButton(
                      tooltip: 'Effacer',
                      icon: const Icon(Icons.close_rounded),
                      onPressed: () {
                        _champ.clear();
                        setState(() => _recherche = '');
                      },
                    )),
          inputFormatters: [
            FilteringTextInputFormatter.allow(RegExp(r"[\p{L}\p{N} '+.-]", unicode: true)),
            LengthLimitingTextInputFormatter(60),
          ],
          textInputAction: TextInputAction.search,
          onSubmitted: (v) => setState(() => _recherche = Saisies.nettoyer(v)),
        ),
        espaceGestion,
        Asynchrone(
          valeur: resultats,
          reessayer: () => ref.invalidate(rechercheChauffeursProvider(_recherche)),
          donnees: (liste) => ListeGestion(
            titre: _recherche.isEmpty ? 'Chauffeurs du parc' : 'Résultats pour « $_recherche »',
            action: _peutAjouter
                ? FilledButton.icon(
                    key: const Key('bouton-nouveau-chauffeur'),
                    onPressed: () async {
                      final id = await ajouterChauffeur(context, ref.read(chauffeurRepositoryProvider));
                      if (id != null && context.mounted) context.go('/gestion/inscriptions/$id');
                    },
                    icon: const Icon(Icons.person_add_alt_1_rounded),
                    label: const Text('Ajouter un chauffeur'),
                  )
                : null,
            sousTitre: liste.isEmpty ? null : '${liste.length} chauffeur${liste.length > 1 ? 's' : ''}',
            vide: _recherche.isEmpty ? 'Aucun chauffeur' : 'Aucun chauffeur ne correspond',
            lignes: [
              for (final c in liste)
                LigneGestion(
                  avatar: AvatarInitiales(c.nomComplet.isEmpty ? '?' : c.nomComplet),
                  titre: c.nomComplet.isEmpty ? (c.telephone ?? c.id) : c.nomComplet,
                  badge: PastilleStatutPremium(
                      texte: _statutYango(c.workStatusYango).$1, couleur: _statutYango(c.workStatusYango).$2),
                  sousTitre: '${c.telephone ?? ''} · Niveau ${niveau(c.niveau)}',
                  onTap: () => context.go('/gestion/chauffeurs/${c.id}'),
                ),
            ],
          ),
        ),
      ],
    );
  }
}
