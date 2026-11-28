import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../domain/entities/connexion_a_valider.dart';
import '../providers/validation_connexion_providers.dart';

/// Connexions sur un nouveau téléphone à valider (ADR 0017), pour le prospecteur ([gestion] faux) ou le back-office.
/// La liste se rafraîchit seule : le demandeur attend, devant son téléphone.
class ListeConnexionsAValider extends ConsumerStatefulWidget {
  const ListeConnexionsAValider({super.key, required this.gestion});

  final bool gestion;

  /// Rafraîchissement automatique de la liste.
  static const intervalle = Duration(seconds: 15);

  @override
  ConsumerState<ListeConnexionsAValider> createState() => _ListeConnexionsAValiderState();
}

class _ListeConnexionsAValiderState extends ConsumerState<ListeConnexionsAValider> {
  Timer? _rafraichissement;

  @override
  void initState() {
    super.initState();
    _rafraichissement = Timer.periodic(
      ListeConnexionsAValider.intervalle,
      (_) => ref.invalidate(connexionsAValiderProvider(widget.gestion)),
    );
  }

  @override
  void dispose() {
    _rafraichissement?.cancel();
    super.dispose();
  }

  Future<void> _decider(ConnexionAValider c, {required bool accepter}) async {
    final qui = c.chauffeur ? 'ce chauffeur' : 'ce prospecteur';
    final confirme = await showDialog<bool>(
      context: context,
      builder: (context) => _Confirmation(
        accepter: accepter,
        titre: accepter ? 'Valider la connexion ?' : 'Refuser la connexion ?',
        nom: c.nom,
        texte: accepter
            ? 'Validez seulement si ${c.nom} vous l\'a demandé : '
                  'ne validez jamais une demande que vous n\'attendiez pas. Dans le doute, appelez.'
            : 'La connexion de $qui sur ce téléphone sera bloquée. Il pourra refaire une demande.',
      ),
    );
    if (confirme != true || !mounted) return;
    final ok = await executer(
      context,
      () => ref.read(validationConnexionRepositoryProvider(widget.gestion)).decider(c.id, accepter: accepter).ouEchec(),
      succes: accepter ? 'Connexion validée : ${c.nom} peut entrer.' : 'Connexion refusée.',
    );
    if (ok) ref.invalidate(connexionsAValiderProvider(widget.gestion));
  }

  @override
  Widget build(BuildContext context) {
    final connexions = ref.watch(connexionsAValiderProvider(widget.gestion));
    return RefreshIndicator(
      onRefresh: () => ref.refresh(connexionsAValiderProvider(widget.gestion).future),
      child: Asynchrone(
        valeur: connexions,
        reessayer: () => ref.invalidate(connexionsAValiderProvider(widget.gestion)),
        // Largeur bornée : sur grand écran, une carte de 640 px au plus, centrée, plutôt qu'une bande pleine largeur.
        donnees: (liste) => ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          children: [
            Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 640),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    _Explication(gestion: widget.gestion),
                    const SizedBox(height: 18),
                    if (liste.isEmpty)
                      const EtatVide(
                        icone: Icons.verified_user_outlined,
                        texte: 'Aucune connexion à valider pour le moment',
                      )
                    else ...[
                      TitreSection('${liste.length} en attente'),
                      for (final c in liste) ...[
                        _CarteConnexion(
                          connexion: c,
                          onValider: () => _decider(c, accepter: true),
                          onRefuser: () => _decider(c, accepter: false),
                        ),
                        const SizedBox(height: 12),
                      ],
                    ],
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Explication extends StatelessWidget {
  const _Explication({required this.gestion});

  final bool gestion;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return CarteVedette(
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 44,
            height: 44,
            decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
            child: Icon(Icons.shield_outlined, color: scheme.primary),
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'Vous protégez leurs comptes',
                  style: theme.textTheme.titleSmall?.copyWith(
                    fontWeight: FontWeight.w800,
                    color: scheme.onPrimaryContainer,
                  ),
                ),
                const SizedBox(height: 4),
                Text(
                  gestion
                      ? 'Chauffeurs sans prospecteur et prospecteurs sans superviseur se connectent sur un nouveau '
                            'téléphone : confirmez que c\'est bien eux.'
                      : 'Les chauffeurs que vous avez inscrits, et les prospecteurs que vous supervisez, se connectent sur '
                            'un nouveau téléphone : confirmez que c\'est bien eux.',
                  style: theme.textTheme.bodySmall?.copyWith(height: 1.4, color: scheme.onPrimaryContainer),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _CarteConnexion extends StatelessWidget {
  const _CarteConnexion({required this.connexion, required this.onValider, required this.onRefuser});

  final ConnexionAValider connexion;
  final VoidCallback onValider;
  final VoidCallback onRefuser;

  static String _depuis(DateTime date) {
    final minutes = DateTime.now().difference(date).inMinutes;
    return minutes < 1 ? 'à l\'instant' : 'il y a $minutes min';
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final c = connexion;
    final reste = c.expireLe.difference(DateTime.now()).inMinutes;
    return CartePremium(
      key: Key('connexion-${c.id}'),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              CircleAvatar(
                radius: 22,
                backgroundColor: scheme.primaryContainer,
                child: Text(
                  c.nom.isEmpty ? '?' : c.nom.characters.first.toUpperCase(),
                  style: TextStyle(fontWeight: FontWeight.w800, fontSize: 18, color: scheme.onPrimaryContainer),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(c.nom, style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
                    Text(c.telephone, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                  ],
                ),
              ),
              PastilleStatutPremium(
                texte: c.chauffeur ? 'Chauffeur' : 'Prospecteur',
                couleur: c.chauffeur ? Colors.amber : Colors.blueGrey,
              ),
            ],
          ),
          const SizedBox(height: 12),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
            decoration: BoxDecoration(color: scheme.surfaceContainerLow, borderRadius: BorderRadius.circular(12)),
            child: Row(
              children: [
                Icon(Icons.smartphone_rounded, size: 18, color: scheme.onSurfaceVariant),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    '${c.appareil ?? 'Nouveau téléphone'} · ${_depuis(c.creeLe)}',
                    style: theme.textTheme.bodySmall?.copyWith(fontWeight: FontWeight.w600),
                  ),
                ),
                Icon(Icons.timer_outlined, size: 16, color: scheme.onSurfaceVariant),
                const SizedBox(width: 4),
                Text(
                  reste <= 0 ? 'expire' : '$reste min',
                  style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),
          Row(
            children: [
              Expanded(
                child: OutlinedButton.icon(
                  key: Key('refuser-${c.id}'),
                  onPressed: onRefuser,
                  icon: Icon(Icons.close_rounded, color: scheme.error),
                  label: Text(
                    'Refuser',
                    style: TextStyle(color: scheme.error, fontWeight: FontWeight.w700),
                  ),
                  style: OutlinedButton.styleFrom(
                    minimumSize: const Size.fromHeight(48),
                    side: BorderSide(color: scheme.error.withValues(alpha: 0.4)),
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                  ),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: FilledButton.icon(
                  key: Key('valider-${c.id}'),
                  onPressed: onValider,
                  icon: const Icon(Icons.check_rounded),
                  label: const Text('Valider', style: TextStyle(fontWeight: FontWeight.w700)),
                  style: FilledButton.styleFrom(
                    minimumSize: const Size.fromHeight(48),
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

/// Confirmation compacte (400 px au plus, marges réduites sur téléphone) : icône, question, explication courte,
/// deux boutons de même largeur.
class _Confirmation extends StatelessWidget {
  const _Confirmation({required this.accepter, required this.titre, required this.nom, required this.texte});

  final bool accepter;
  final String titre;
  final String nom;
  final String texte;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final etroit = MediaQuery.sizeOf(context).width < 400;
    return Dialog(
      insetPadding: EdgeInsets.symmetric(horizontal: etroit ? 16 : 40, vertical: 24),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(22)),
      backgroundColor: scheme.surfaceContainerLowest,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 400),
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(22, 22, 22, 18),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 52,
                height: 52,
                decoration: BoxDecoration(
                  color: accepter ? scheme.primaryContainer : scheme.errorContainer,
                  shape: BoxShape.circle,
                ),
                child: Icon(
                  accepter ? Icons.verified_user_outlined : Icons.gpp_bad_outlined,
                  color: accepter ? scheme.onPrimaryContainer : scheme.onErrorContainer,
                ),
              ),
              const SizedBox(height: 14),
              Text(
                titre,
                textAlign: TextAlign.center,
                style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800),
              ),
              const SizedBox(height: 4),
              Text(
                nom,
                textAlign: TextAlign.center,
                style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w700, color: scheme.primary),
              ),
              const SizedBox(height: 10),
              Text(
                texte,
                textAlign: TextAlign.center,
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.45),
              ),
              const SizedBox(height: 18),
              Row(
                children: [
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () => Navigator.pop(context, false),
                      style: OutlinedButton.styleFrom(
                        minimumSize: const Size.fromHeight(46),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                      ),
                      child: const Text('Annuler'),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: FilledButton(
                      key: const Key('confirmer-decision-connexion'),
                      onPressed: () => Navigator.pop(context, true),
                      style: FilledButton.styleFrom(
                        minimumSize: const Size.fromHeight(46),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                        backgroundColor: accepter ? null : scheme.error,
                        foregroundColor: accepter ? null : scheme.onError,
                      ),
                      child: Text(accepter ? 'Valider' : 'Refuser'),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
