import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/utils/formateur_telephone.dart';
import '../../../../core/utils/formatters.dart';
import '../../../../core/widgets/actions.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/asynchrone.dart';
import '../../../../core/widgets/tuile_raccourci.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../auth/presentation/providers/auth_controller.dart';
import '../../../../core/error/failure.dart';
import '../../domain/entities/demande_numero.dart';
import '../providers/changement_numero_providers.dart';

/// Changement de numéro (ADR 0037) : nouveau numéro saisi deux fois, puis suivi de la demande jusqu'à la
/// vérification par un administrateur. Rien ne change avant son accord.
class ChangementNumeroPage extends ConsumerWidget {
  const ChangementNumeroPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final demande = ref.watch(maDemandeNumeroProvider);
    if (demande.hasValue) {
      final d = demande.value;
      return d != null && d.ouverte ? _Suivi(d) : _SaisieNumero(precedente: d);
    }
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de numéro'),
      body: Asynchrone(
        valeur: demande,
        reessayer: () => ref.invalidate(maDemandeNumeroProvider),
        donnees: (_) => const SizedBox.shrink(),
      ),
    );
  }
}

class _SaisieNumero extends ConsumerStatefulWidget {
  const _SaisieNumero({this.precedente});

  final DemandeNumero? precedente;

  @override
  ConsumerState<_SaisieNumero> createState() => _SaisieNumeroState();
}

class _SaisieNumeroState extends ConsumerState<_SaisieNumero> {
  final _nouveau = TextEditingController();
  final _confirmation = TextEditingController();
  bool _envoi = false;
  String? _erreurNouveau;
  String? _erreurConfirmation;
  String? _erreur;

  @override
  void dispose() {
    _nouveau.dispose();
    _confirmation.dispose();
    super.dispose();
  }

  Future<void> _envoyer() async {
    final numero = chiffresTelephone(_nouveau.text);
    final actuel = ref.read(sessionProvider).valueOrNull?.telephone;
    setState(() {
      _erreur = null;
      _erreurNouveau = numero.length != FormateurTelephone.chiffres
          ? 'Numéro à 10 chiffres attendu'
          : (actuel != null && numero == chiffresTelephone(actuel) ? 'C\'est déjà votre numéro' : null);
      _erreurConfirmation = _erreurNouveau == null && chiffresTelephone(_confirmation.text) != numero
          ? 'Les deux numéros ne sont pas identiques'
          : null;
    });
    if (_erreurNouveau != null || _erreurConfirmation != null) return;
    setState(() => _envoi = true);
    final appareil = await ref.read(authControllerProvider.notifier).sessionAppareil();
    if (!mounted) return;
    if (appareil == null) {
      setState(() {
        _envoi = false;
        _erreur = 'Déconnectez-vous, reconnectez-vous, puis réessayez.';
      });
      return;
    }
    final resultat = await ref
        .read(changementNumeroRepositoryProvider)
        .demander(numero, jetonAppareil: appareil.jeton, appareilId: appareil.appareilId);
    if (!mounted) return;
    resultat.match(
      (echec) => setState(() {
        _envoi = false;
        _erreur = echec.message;
      }),
      // La page passe d'elle-même au suivi.
      (_) => ref.invalidate(maDemandeNumeroProvider),
    );
  }

  Widget _champ(Key cle, String libelle, TextEditingController c, String? erreur, {bool premier = false}) {
    final theme = Theme.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(libelle, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
      const SizedBox(height: 8),
      TextField(
        key: cle,
        controller: c,
        autofocus: premier,
        enabled: !_envoi,
        keyboardType: TextInputType.phone,
        textInputAction: premier ? TextInputAction.next : TextInputAction.done,
        inputFormatters: [FormateurTelephone()],
        // Le numéro doit être tapé deux fois : le recopier garderait la faute de frappe.
        enableInteractiveSelection: premier,
        style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1.5),
        decoration: decorationChampPremium(context,
            icone: Icons.phone_iphone_rounded, hint: '07 00 00 00 00', erreur: erreur),
        onSubmitted: premier ? null : (_) => _envoi ? null : _envoyer(),
      ),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final telephone = ref.watch(sessionProvider).valueOrNull?.telephone;
    final p = widget.precedente;
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de numéro'),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
        children: [
          if (p != null && p.statut == StatutDemandeNumero.refusee) ...[
            _Encadre(
              key: const Key('refus-precedent'),
              icone: Icons.block_rounded,
              texte: 'Votre dernière demande a été refusée${p.motif == null ? '.' : ' : ${p.motif}'}',
              fond: scheme.errorContainer,
              encre: scheme.onErrorContainer,
            ),
            const SizedBox(height: 14),
          ] else if (p != null && p.statut == StatutDemandeNumero.expiree) ...[
            _Encadre(
              icone: Icons.timer_off_outlined,
              texte: 'Votre dernière demande a expiré sans réponse. Prévenez votre gestionnaire avant d\'en refaire une.',
              fond: scheme.surfaceContainerHigh,
              encre: scheme.onSurface,
            ),
            const SizedBox(height: 14),
          ],
          if (telephone != null) ...[
            const TitreSection('Numéro actuel'),
            CartePremium(
              child: Row(children: [
                const PastilleIcone(Icons.phone_iphone_rounded, taille: 44),
                const SizedBox(width: 14),
                Expanded(
                  child: Text(telephoneAffiche(telephone),
                      style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1)),
                ),
              ]),
            ),
            const SizedBox(height: 22),
          ],
          const TitreSection('Nouveau numéro'),
          CartePremium(
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              _champ(const Key('champ-nouveau-numero'), 'Nouveau numéro', _nouveau, _erreurNouveau, premier: true),
              const SizedBox(height: 16),
              _champ(const Key('champ-confirmation-numero'), 'Saisissez-le une deuxième fois', _confirmation,
                  _erreurConfirmation),
            ]),
          ),
          const SizedBox(height: 14),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Icon(Icons.info_outline_rounded, size: 18, color: scheme.onSurfaceVariant),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                'Un administrateur vous appellera pour vérifier. Votre numéro changera aussi chez Yango.',
                style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
              ),
            ),
          ]),
          if (_erreur != null) ...[
            const SizedBox(height: 14),
            _Encadre(
              key: const Key('erreur-numero'),
              icone: Icons.error_outline_rounded,
              texte: _erreur!,
              fond: scheme.errorContainer,
              encre: scheme.onErrorContainer,
            ),
          ],
          const SizedBox(height: 24),
          FilledButton(
            key: const Key('bouton-demander-numero'),
            onPressed: _envoi ? null : _envoyer,
            style: styleBoutonPrincipal(),
            child: contenuBouton(context, 'Envoyer la demande', icone: Icons.send_rounded, occupe: _envoi),
          ),
        ],
      ),
    );
  }
}

/// Demande en attente : contacter le partenaire, et l'annulation. L'application la relit régulièrement
/// (`suiviNumeroProvider`) : une fois le numéro changé, le serveur ferme la session et l'application revient à la
/// connexion.
class _Suivi extends ConsumerStatefulWidget {
  const _Suivi(this.demande);

  final DemandeNumero demande;

  @override
  ConsumerState<_Suivi> createState() => _SuiviState();
}

class _SuiviState extends ConsumerState<_Suivi> {
  bool _envoi = false;

  Future<void> _annuler() async {
    final telephone = ref.read(sessionProvider).valueOrNull?.telephone;
    final confirme = await ouvrirFeuillePremium<bool>(
      context,
      cle: const Key('feuille-annuler-numero'),
      titre: 'Annuler la demande ?',
      contenu: (feuille) => [
        GrilleTuiles(tuiles: [
          TuileRaccourci(
            texteEntier: true,
            icone: Icons.phone_disabled_rounded,
            titre: 'Demande à annuler',
            sousTitre: 'Nouveau numéro : ${telephoneMasque(widget.demande.nouveauTelephoneMasque)}',
            attenue: true,
          ),
          TuileRaccourci(
            texteEntier: true,
            icone: Icons.phone_iphone_rounded,
            titre: 'Votre numéro ne change pas',
            sousTitre: telephone == null
                ? 'Continuez avec votre numéro actuel.'
                : 'Continuez avec le ${telephoneAffiche(telephone).replaceAll(' ', '\u00A0')}.',
          ),
        ]),
        ActionsFeuille(
          action: 'Annuler la demande',
          icone: Icons.close_rounded,
          renoncer: 'Garder ma demande',
          danger: true,
          cleAction: const Key('bouton-confirmer-annulation'),
          onAction: () => Navigator.pop(feuille, true),
        ),
      ],
    );
    if (confirme != true || !mounted) return;
    setState(() => _envoi = true);
    final ok = await executer(context, () => ref.read(changementNumeroRepositoryProvider).annuler().ouEchec(),
        succes: 'Demande annulée. Votre numéro ne change pas.');
    ref.invalidate(maDemandeNumeroProvider);
    if (!mounted) return;
    if (ok) return context.pop();
    setState(() => _envoi = false);
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final d = widget.demande;
    return Scaffold(
      appBar: const AppHeader(title: 'Changer de numéro'),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(maDemandeNumeroProvider.future),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          children: [
            CarteVedette(
              child: Row(children: [
                Container(
                  width: 48,
                  height: 48,
                  decoration: BoxDecoration(color: scheme.surfaceContainerLowest, shape: BoxShape.circle),
                  child: Icon(Icons.hourglass_top_rounded, color: scheme.primary),
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text('Demande en attente',
                        key: const Key('numero-en-attente'),
                        style: theme.textTheme.titleMedium
                            ?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
                    const SizedBox(height: 2),
                    Text('Nouveau numéro : ${telephoneMasque(d.nouveauTelephoneMasque)}',
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onPrimaryContainer)),
                  ]),
                ),
              ]),
            ),
            const SizedBox(height: 14),
            _Encadre(
              key: const Key('conseil-partenaire'),
              icone: Icons.support_agent_rounded,
              texte: 'Contactez votre partenaire afin qu\'il valide votre demande.',
              fond: scheme.surfaceContainerHigh,
              encre: scheme.onSurface,
            ),
            const SizedBox(height: 14),
            Text(
              'Sans réponse, la demande expire le ${dateHeure(d.expireLe)}. D\'ici là, votre numéro actuel continue de '
              'fonctionner.',
              style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.4),
            ),
            const SizedBox(height: 24),
            if (d.annulable)
              OutlinedButton.icon(
                key: const Key('bouton-annuler-numero'),
                onPressed: _envoi ? null : _annuler,
                style: OutlinedButton.styleFrom(
                  minimumSize: const Size.fromHeight(52),
                  foregroundColor: scheme.error,
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayonChampPremium)),
                ),
                icon: const Icon(Icons.close_rounded),
                label: const Text('Annuler ma demande'),
              ),
          ],
        ),
      ),
    );
  }
}

class _Encadre extends StatelessWidget {
  const _Encadre({super.key, required this.icone, required this.texte, required this.fond, required this.encre});

  final IconData icone;
  final String texte;
  final Color fond;
  final Color encre;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(14)),
        child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Icon(icone, color: encre, size: 20),
          const SizedBox(width: 10),
          Expanded(child: Text(texte, style: TextStyle(color: encre, height: 1.35))),
        ]),
      );
}
