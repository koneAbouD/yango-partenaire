import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../providers/situation_providers.dart';

/// Moyens de remboursement disponibles au lot 1 (mobile money au lot 4) : le reste dû en vedette, puis chaque
/// moyen avec son état (disponible, actif, bientôt).
class RembourserPage extends ConsumerWidget {
  const RembourserPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final situation = ref.watch(maSituationProvider);
    return Scaffold(
      appBar: const AppHeader(title: 'Rembourser'),
      body: Asynchrone(
        valeur: situation,
        reessayer: () => ref.invalidate(maSituationProvider),
        donnees: (s) {
          final echeance = s.prochaineEcheance;
          return ListView(padding: const EdgeInsets.fromLTRB(16, 4, 16, 24), children: [
            CarteVedette(
              child: ChiffreVedette(
                libelle: 'Reste à rembourser',
                valeur: fcfa(s.encours),
                detail: echeance == null
                    ? 'Aucune échéance à venir'
                    : 'Prochaine échéance : ${fcfa(s.montantProchaineEcheance)} avant le ${dateHeure(echeance)}',
              ),
            ),
            const SizedBox(height: 22),
            const TitreSection('Moyens de paiement'),
            CarteListe(children: [
              const LignePremium(
                icone: Icons.storefront_outlined,
                titre: 'En espèces',
                sousTitre: 'Auprès de votre gestionnaire, qui vous remet un reçu. Le paiement est imputé sur '
                    'l\'échéance la plus ancienne.',
                sousTitreLignes: 4,
                badge: PastilleStatutPremium(texte: 'Disponible', couleur: Colors.green),
              ),
              LignePremium(
                icone: Icons.autorenew_rounded,
                titre: 'Retenue sur le solde Yango',
                sousTitre: s.retenueAutomatiqueActive
                    ? 'À l\'échéance, le montant dû est prélevé sur vos gains en vous laissant un solde suffisant '
                        'pour continuer à travailler.'
                    : 'Elle nécessite votre accord écrit dans la convention d\'avance.',
                sousTitreLignes: 4,
                badge: s.retenueAutomatiqueActive
                    ? const PastilleStatutPremium(texte: 'Active', couleur: Colors.green)
                    : const PastilleStatutPremium(texte: 'Non activée', couleur: Colors.grey),
              ),
              const LignePremium(
                icone: Icons.phone_android_rounded,
                titre: 'Mobile money',
                sousTitre: 'Wave, Orange Money, MTN MoMo, Moov Money',
                attenue: true,
                badge: PastilleStatutPremium(texte: 'Bientôt', couleur: Colors.orange),
              ),
            ]),
          ]);
        },
      ),
    );
  }
}
