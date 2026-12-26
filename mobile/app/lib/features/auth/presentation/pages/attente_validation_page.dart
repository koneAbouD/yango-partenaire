import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/widgets/app_header.dart';
import '../../domain/entities/resultat_connexion.dart';
import '../providers/auth_controller.dart';
import '../widgets/ui_auth.dart';

/// Connexion sur un nouveau téléphone, en attente de validation (ADR 0017) : le prospecteur qui a inscrit le
/// chauffeur, le superviseur d'un prospecteur, ou un gestionnaire doit confirmer. La page interroge le backend
/// régulièrement ; acceptée, la session s'ouvre et le routeur passe au choix (ou à la reprise) du code d'accès.
/// Après un code oublié (ADR 0041), c'est un administrateur qui valide.
class AttenteValidationPage extends ConsumerStatefulWidget {
  const AttenteValidationPage({
    super.key,
    required this.demande,
    this.nouveauCode = false,
    this.codeBloque = false,
    this.echecEnvoi,
    this.envoiEnCours = false,
    this.onRenvoyer,
    this.onQuitter,
  });

  /// `null` : la demande n'a pas pu partir, il reste à la renvoyer.
  final DemandeValidation? demande;

  /// Demande d'un nouveau code d'accès (ADR 0041), et non validation de ce téléphone.
  final bool nouveauCode;
  final bool codeBloque;
  final String? echecEnvoi;
  final bool envoiEnCours;
  final VoidCallback? onRenvoyer;

  /// Remplace le retour à la page précédente.
  final VoidCallback? onQuitter;

  /// Intervalle de suivi : assez court pour une ouverture quasi immédiate après la validation.
  static const intervalle = Duration(seconds: 4);

  @override
  ConsumerState<AttenteValidationPage> createState() => _AttenteValidationPageState();
}

class _AttenteValidationPageState extends ConsumerState<AttenteValidationPage> {
  Timer? _suivi;
  Timer? _horloge;
  bool _enCours = false;
  String? _echec;
  Duration _reste = Duration.zero;

  @override
  void initState() {
    super.initState();
    if (widget.demande == null) {
      _echec = widget.echecEnvoi ?? 'Votre demande n\'est pas encore partie.';
      return;
    }
    _majReste();
    _suivi = Timer.periodic(AttenteValidationPage.intervalle, (_) => _suivre());
    _horloge = Timer.periodic(const Duration(seconds: 1), (_) => _majReste());
  }

  @override
  void dispose() {
    _arreter();
    super.dispose();
  }

  void _arreter() {
    _suivi?.cancel();
    _horloge?.cancel();
  }

  void _majReste() {
    if (!mounted) return;
    final reste = widget.demande!.expireLe.difference(DateTime.now());
    setState(() => _reste = reste.isNegative ? Duration.zero : reste);
  }

  Future<void> _suivre() async {
    if (_enCours || _echec != null) return;
    _enCours = true;
    try {
      // Acceptée : la session s'ouvre et le routeur quitte cette page.
      if (await ref.read(authControllerProvider.notifier).suivreDemande(widget.demande!)) _arreter();
    } catch (e) {
      // Panne réseau passagère : on réessaie au prochain tour. Refus, expiration : on s'arrête et on le dit.
      if (Failure.depuis(e) is! NetworkFailure) {
        _arreter();
        if (mounted) setState(() => _echec = messageAuth(e));
      }
    } finally {
      _enCours = false;
    }
  }

  bool get _codeOublie => widget.nouveauCode;

  bool get _parGestion => widget.demande?.parGestion ?? true;

  String get _valideur => _parGestion
      ? 'un gestionnaire'
      : '${widget.demande?.nomValideur ?? 'votre prospecteur'}, qui vous a inscrit,';

  String get _compteARebours {
    final m = _reste.inMinutes;
    final s = _reste.inSeconds % 60;
    return '$m:${s.toString().padLeft(2, '0')}';
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final echec = _echec;
    return Scaffold(
      appBar: const AppHeader(title: ''),
      body: CorpsAuth(children: [
        Center(
          child: Container(
            width: 88,
            height: 88,
            decoration: BoxDecoration(
              color: echec == null ? scheme.primaryContainer : scheme.errorContainer,
              shape: BoxShape.circle,
            ),
            child: Icon(
              echec == null ? Icons.verified_user_outlined : Icons.gpp_bad_outlined,
              size: 44,
              color: echec == null ? scheme.onPrimaryContainer : scheme.onErrorContainer,
            ),
          ),
        ),
        const SizedBox(height: 20),
        Text(
          echec != null
              ? (_codeOublie ? (widget.demande == null ? 'Demande non envoyée' : 'Nouveau code non validé') : 'Connexion non validée')
              : (_codeOublie ? 'Demande de nouveau code' : 'Validation de ce téléphone'),
          key: const Key('titre-attente-validation'),
          textAlign: TextAlign.center,
          style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.5),
        ),
        const SizedBox(height: 10),
        Text(
          echec == null
              ? (_codeOublie
                  ? '${widget.codeBloque ? 'Code incorrect à plusieurs reprises. ' : ''}Pour protéger votre compte, un '
                      'administrateur doit accepter avant que vous choisissiez un nouveau code.'
                  : 'Pour protéger votre compte, $_valideur doit confirmer votre connexion sur ce téléphone.')
              : _codeOublie
                  ? 'Un administrateur doit accepter avant que vous choisissiez un nouveau code.'
                  : 'Reconnectez-vous pour envoyer une nouvelle demande.',
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyMedium?.copyWith(height: 1.45, color: scheme.onSurfaceVariant),
        ),
        const SizedBox(height: 28),
        if (echec != null)
          BandeauAuth(key: const Key('echec-validation'), message: echec)
        else
          CarteAuth(children: [
            Row(children: [
              SizedBox.square(
                dimension: 22,
                child: CircularProgressIndicator(strokeWidth: 2.4, color: scheme.primary),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Text('En attente de validation…',
                    style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(color: scheme.primaryContainer, borderRadius: BorderRadius.circular(20)),
                child: Text(
                  _compteARebours,
                  key: const Key('compte-a-rebours'),
                  style: theme.textTheme.labelLarge?.copyWith(
                    fontWeight: FontWeight.w800,
                    color: scheme.onPrimaryContainer,
                    fontFeatures: const [FontFeature.tabularFigures()],
                  ),
                ),
              ),
            ]),
            const SizedBox(height: 16),
            Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.call_outlined, size: 18, color: scheme.onSurfaceVariant),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  _codeOublie
                      ? 'Appelez votre administrateur et gardez cette page ouverte : la demande apparaît dans son back-office.'
                      : _parGestion
                      ? 'Prévenez votre gestionnaire : la demande apparaît dans son back-office.'
                      : 'Prévenez-le : la demande apparaît dans son application, rubrique « Connexions à valider ».',
                  style: theme.textTheme.bodySmall?.copyWith(height: 1.4, color: scheme.onSurfaceVariant),
                ),
              ),
            ]),
          ]),
        const SizedBox(height: 20),
        if (echec != null && widget.onRenvoyer != null) ...[
          BoutonAuth(
            key: const Key('bouton-renvoyer-demande'),
            libelle: widget.demande == null ? 'Envoyer la demande' : 'Renvoyer la demande',
            icone: Icons.send_rounded,
            occupe: widget.envoiEnCours,
            onPressed: widget.onRenvoyer,
          ),
          const SizedBox(height: 12),
        ],
        OutlinedButton(
          key: const Key('bouton-annuler-validation'),
          onPressed: widget.envoiEnCours ? null : widget.onQuitter ?? () => context.pop(),
          style: OutlinedButton.styleFrom(
            minimumSize: const Size.fromHeight(52),
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
          ),
          child: Text(_codeOublie
              ? 'Utiliser un autre numéro'
              : echec == null
                  ? 'Annuler'
                  : 'Revenir à la connexion'),
        ),
        const SizedBox(height: 32),
        const PiedAuth(),
      ]),
    );
  }
}
