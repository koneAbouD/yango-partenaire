import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/numero_a_verifier.dart';
import '../providers/changement_numero_providers.dart';
import '../widgets/dialogues_numero.dart';

/// Back-office : changements de numéro à vérifier par téléphone (ADR 0037), les plus anciens d'abord.
class NumerosAVerifierPage extends ConsumerStatefulWidget {
  const NumerosAVerifierPage({super.key});

  /// Rafraîchissement automatique de la liste.
  static const intervalle = Duration(seconds: 30);

  @override
  ConsumerState<NumerosAVerifierPage> createState() => _NumerosAVerifierPageState();
}

class _NumerosAVerifierPageState extends ConsumerState<NumerosAVerifierPage> {
  late final Timer _rafraichissement;

  @override
  void initState() {
    super.initState();
    _rafraichissement =
        Timer.periodic(NumerosAVerifierPage.intervalle, (_) => ref.invalidate(numerosAVerifierProvider));
  }

  @override
  void dispose() {
    _rafraichissement.cancel();
    super.dispose();
  }

  Future<void> _verifier(NumeroAVerifier n) async {
    await verifierNumero(context, ref.read(changementNumeroRepositoryProvider), n);
    if (mounted) ref.invalidate(numerosAVerifierProvider);
  }

  Future<void> _refuser(NumeroAVerifier n) async {
    await refuserNumero(context, ref.read(changementNumeroRepositoryProvider), n);
    if (mounted) ref.invalidate(numerosAVerifierProvider);
  }

  @override
  Widget build(BuildContext context) => RefreshIndicator(
        onRefresh: () => ref.refresh(numerosAVerifierProvider.future),
        child: Asynchrone(
          valeur: ref.watch(numerosAVerifierProvider),
          reessayer: () => ref.invalidate(numerosAVerifierProvider),
          donnees: (liste) => ListView(
            padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
            children: [
              Center(
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 640),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                    const _Explication(),
                    const SizedBox(height: 18),
                    if (liste.isEmpty)
                      const EtatVide(icone: Icons.phone_iphone_rounded, texte: 'Aucun changement de numéro à vérifier')
                    else ...[
                      TitreSection('${liste.length} à vérifier'),
                      for (final n in liste) ...[
                        _CarteNumeroAVerifier(n, onVerifier: () => _verifier(n), onRefuser: () => _refuser(n)),
                        const SizedBox(height: 12),
                      ],
                    ],
                  ]),
                ),
              ),
            ],
          ),
        ),
      );
}

class _Explication extends StatelessWidget {
  const _Explication();

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return CarteVedette(
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Container(
          width: 44,
          height: 44,
          decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
          child: Icon(Icons.phone_in_talk_outlined, color: scheme.primary),
        ),
        const SizedBox(width: 14),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('Deux appels avant d\'accepter',
                style: theme.textTheme.titleSmall
                    ?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
            const SizedBox(height: 4),
            Text(
              'Appelez l\'ancien numéro, puis faites-vous rappeler depuis le nouveau. Qui tient le numéro tient le '
              'compte : dans le doute, refusez.',
              style: theme.textTheme.bodySmall?.copyWith(height: 1.4, color: scheme.onPrimaryContainer),
            ),
          ]),
        ),
      ]),
    );
  }
}

class _CarteNumeroAVerifier extends StatelessWidget {
  const _CarteNumeroAVerifier(this.numero, {required this.onVerifier, required this.onRefuser});

  final NumeroAVerifier numero;
  final VoidCallback onVerifier;
  final VoidCallback onRefuser;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final n = numero;
    final reste = n.expireLe.difference(DateTime.now());
    return CartePremium(
      key: Key('numero-${n.id}'),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          const PastilleIcone(Icons.person_outline_rounded, taille: 44),
          const SizedBox(width: 12),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(n.nom, style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
              Text('Numéro actuel : ${telephoneAffiche(n.ancienTelephone)}',
                  style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
            ]),
          ),
          if (n.enCours) const PastilleStatutPremium(texte: 'En cours', couleur: Colors.blue),
        ]),
        const SizedBox(height: 12),
        Wrap(spacing: 16, runSpacing: 6, children: [
          _Info(Icons.edit_note_rounded,
              n.parGestion ? 'Demande faite au back-office' : 'Demande du chauffeur, ${depuis(n.creeLe)}'),
          _Info(Icons.timer_outlined, reste.isNegative ? 'Délai dépassé' : 'Expire dans ${duree(reste)}'),
          if (n.prospecteur) const _Info(Icons.groups_outlined, 'Aussi prospecteur : son compte suivra'),
          if (n.secondePersonneRequise)
            const _Info(Icons.group_add_outlined, 'Votre demande : une autre personne doit la vérifier'),
        ]),
        const SizedBox(height: 14),
        Row(children: [
          Expanded(
            child: OutlinedButton(
              key: Key('refuser-numero-${n.id}'),
              onPressed: n.enCours ? null : onRefuser,
              child: const Text('Refuser'),
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: FilledButton.icon(
              key: Key('verifier-numero-${n.id}'),
              onPressed: n.secondePersonneRequise ? null : onVerifier,
              icon: const Icon(Icons.phone_in_talk_rounded, size: 18),
              label: const Text('Vérifier'),
            ),
          ),
        ]),
      ]),
    );
  }
}

class _Info extends StatelessWidget {
  const _Info(this.icone, this.texte);

  final IconData icone;
  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Row(mainAxisSize: MainAxisSize.min, children: [
      Icon(icone, size: 16, color: scheme.onSurfaceVariant),
      const SizedBox(width: 6),
      Flexible(child: Text(texte, style: theme.textTheme.bodySmall?.copyWith(fontWeight: FontWeight.w600))),
    ]);
  }
}
