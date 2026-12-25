import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/widgets/app_header.dart';
import '../../../../core/widgets/logo_application.dart';
import '../../../../core/widgets/ui_premium.dart';
import '../../../auth/domain/entities/session.dart';
import '../../../auth/presentation/pages/choix_code_page.dart';
import '../../../auth/presentation/providers/auth_controller.dart';
import '../../../auth/presentation/widgets/marque_code.dart';
import '../widgets/tuiles_reglages.dart';

/// Réglages, sur le modèle d'Immobilier Manager : carte d'identité, puis sections « Mon compte », « Sécurité » et
/// « Application », et la déconnexion à part. Ouverte depuis l'en-tête des accueils mobiles.
class ReglagesPage extends ConsumerWidget {
  const ReglagesPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final session = ref.watch(sessionProvider).valueOrNull;
    final auth = ref.read(authControllerProvider.notifier);
    final chauffeur = session?.estChauffeur ?? false;
    return Scaffold(
      appBar: const AppHeader(title: 'Réglages'),
      body: ListView(
        padding: EdgeInsets.fromLTRB(16, 4, 16, 24 + MediaQuery.paddingOf(context).bottom),
        children: [
          _CarteProfil(session: session),
          const SizedBox(height: 24),
          // Les notifications n'ont plus de bouton dans l'en-tête de l'accueil chauffeur : elles sont ici.
          if (chauffeur) ...[
            const TitreSectionReglages('Mon compte'),
            CarteReglages(
              children: [
                TuileReglage(
                  key: const Key('reglage-notifications'),
                  icon: Icons.notifications_none_rounded,
                  title: 'Notifications',
                  description: 'Échéances, recharges et messages',
                  onTap: () => context.push('/chauffeur/notifications'),
                ),
              ],
            ),
            const SizedBox(height: 24),
          ],
          const TitreSectionReglages('Sécurité'),
          CarteReglages(
            children: [
              TuileReglage(
                key: const Key('reglage-code'),
                icon: Icons.dialpad_rounded,
                title: 'Modifier mon code',
                description: '${PinService.codeLength} chiffres pour ouvrir l\'application',
                onTap: () => _modifierCode(context),
              ),
              const _LigneBiometrie(),
              TuileReglage(
                key: const Key('reglage-verrouiller'),
                icon: Icons.lock_outline_rounded,
                title: 'Verrouiller maintenant',
                description: 'Le code sera redemandé',
                onTap: () => auth.verrouiller(),
              ),
            ],
          ),
          const SizedBox(height: 24),
          const TitreSectionReglages('Application'),
          CarteReglages(
            children: [
              TuileReglage(
                icon: Icons.info_outline_rounded,
                title: 'À propos',
                description: 'Partenaire TMK, l\'application des partenaires Yango',
                onTap: () => _aPropos(context),
              ),
            ],
          ),
          const SizedBox(height: 24),
          CarteReglages(
            children: [
              TuileReglage(
                key: const Key('reglages-deconnexion'),
                icon: Icons.logout_rounded,
                title: 'Se déconnecter',
                description: 'Votre code est conservé',
                danger: true,
                trailing: const SizedBox.shrink(),
                onTap: () async {
                  if (await confirmerDeconnexion(context)) await auth.deconnecter();
                },
              ),
            ],
          ),
          const SizedBox(height: 28),
          const _PiedDePage(),
        ],
      ),
    );
  }

  Future<void> _modifierCode(BuildContext context) async {
    final change = await Navigator.of(
      context,
    ).push<bool>(MaterialPageRoute(builder: (_) => const ChoixCodePage(changement: true)));
    if (change == true && context.mounted) {
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Code d\'accès modifié.')));
    }
  }

}

/// Carte d'identité en tête de page : dégradé jaune Yango doux, avatar à l'initiale, rôles en pastilles et numéro.
class _CarteProfil extends StatelessWidget {
  const _CarteProfil({required this.session});

  final Session? session;

  List<String> get _roles => [
    if (session?.estChauffeur ?? false) 'Chauffeur',
    if (session?.estProspecteur ?? false) 'Prospecteur',
    if (session?.estGestion ?? false) 'Gestion',
  ];

  /// +2250701020304 → +225 07 01 02 03 04.
  static String _telephone(String brut) {
    final m = RegExp(r'^\+225(\d{10})$').firstMatch(brut);
    if (m == null) return brut;
    final local = m.group(1)!;
    return '+225 ${[for (var i = 0; i < 10; i += 2) local.substring(i, i + 2)].join(' ')}';
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final nom = session?.nom ?? '';
    final telephone = session?.telephone;
    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(rayonCarteReglages + 4),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [scheme.primaryContainer, Color.lerp(scheme.primaryContainer, scheme.surfaceContainerLowest, 0.6)!],
        ),
        border: Border.all(color: scheme.primary.withValues(alpha: 0.12)),
        boxShadow: [
          BoxShadow(color: scheme.primary.withValues(alpha: 0.08), blurRadius: 20, offset: const Offset(0, 6)),
        ],
      ),
      child: Row(
        children: [
          Container(
            width: 60,
            height: 60,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              color: scheme.primary,
              shape: BoxShape.circle,
              border: Border.all(color: scheme.surfaceContainerLowest, width: 3),
            ),
            child: Text(
              nom.isEmpty ? '?' : nom.characters.first.toUpperCase(),
              style: TextStyle(fontSize: 24, fontWeight: FontWeight.w800, color: scheme.onPrimary),
            ),
          ),
          const SizedBox(width: 16),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  nom.isEmpty ? 'Partenaire TMK' : nom,
                  key: const Key('reglages-nom'),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: theme.textTheme.titleMedium?.copyWith(
                    fontSize: 18,
                    fontWeight: FontWeight.w800,
                    letterSpacing: -0.3,
                    color: scheme.onPrimaryContainer,
                  ),
                ),
                if (telephone != null && telephone.isNotEmpty) ...[
                  const SizedBox(height: 4),
                  Row(
                    children: [
                      Icon(
                        Icons.phone_iphone_rounded,
                        size: 14,
                        color: scheme.onPrimaryContainer.withValues(alpha: 0.7),
                      ),
                      const SizedBox(width: 4),
                      Flexible(
                        child: Text(
                          _telephone(telephone),
                          key: const Key('reglages-telephone'),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: theme.textTheme.bodySmall?.copyWith(
                            fontWeight: FontWeight.w600,
                            color: scheme.onPrimaryContainer.withValues(alpha: 0.8),
                          ),
                        ),
                      ),
                    ],
                  ),
                ],
                if (_roles.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  Wrap(
                    spacing: 6,
                    runSpacing: 6,
                    children: [
                      for (final role in _roles)
                        Container(
                          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                          decoration: BoxDecoration(
                            color: scheme.surfaceContainerLowest.withValues(alpha: 0.85),
                            borderRadius: BorderRadius.circular(20),
                          ),
                          child: Text(
                            role,
                            style: theme.textTheme.labelSmall?.copyWith(
                              fontWeight: FontWeight.w700,
                              color: scheme.onPrimaryContainer,
                            ),
                          ),
                        ),
                    ],
                  ),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Pied de page : logo et signature, discrets.
class _PiedDePage extends StatelessWidget {
  const _PiedDePage();

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      children: [
        const LogoApplication(hauteur: 28),
        const SizedBox(height: 8),
        Text(
          'Partenaire TMK',
          style: theme.textTheme.labelSmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
        ),
      ],
    );
  }
}

/// Déverrouillage biométrique : la ligne prend le nom de ce que sait faire l'appareil (Face ID, empreinte…) et
/// n'est actionnable que si une donnée biométrique y est enrôlée ; sinon elle reste en retrait avec le motif.
class _LigneBiometrie extends ConsumerStatefulWidget {
  const _LigneBiometrie();

  @override
  ConsumerState<_LigneBiometrie> createState() => _LigneBiometrieState();
}

class _LigneBiometrieState extends ConsumerState<_LigneBiometrie> {
  BiometricAvailability? _dispo;
  bool _active = false;
  bool _occupee = false;

  /// Position visée pendant la bascule : l'interrupteur s'y place aussitôt, la validation se jouant dans la
  /// fenêtre du système.
  bool? _cible;

  @override
  void initState() {
    super.initState();
    _charger();
  }

  Future<void> _charger() async {
    final auth = ref.read(authControllerProvider.notifier);
    final dispo = await auth.disponibiliteBiometrie();
    final active = await auth.biometrieActive();
    if (!mounted) return;
    setState(() {
      _dispo = dispo;
      _active = active;
    });
  }

  Future<void> _basculer(bool activer) async {
    setState(() {
      _occupee = true;
      _cible = activer;
    });
    final auth = ref.read(authControllerProvider.notifier);
    String? erreur;
    // L'activation passe par une validation biométrique du système : sans elle, la clé du coffre serait rangée
    // pour quelqu'un qui ne saurait pas s'en servir.
    if (activer) {
      erreur = await auth.activerBiometrie();
    } else {
      await auth.desactiverBiometrie();
    }
    if (!mounted) return;
    setState(() {
      _occupee = false;
      _cible = null;
      _active = activer && erreur == null;
    });
    final scheme = Theme.of(context).colorScheme;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          erreur ?? (activer ? 'Déverrouillage biométrique activé.' : 'Déverrouillage biométrique désactivé.'),
        ),
        backgroundColor: erreur == null ? null : scheme.error,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final dispo = _dispo;
    final utilisable = (dispo?.disponible ?? false) && !_occupee;
    return TuileReglage(
      key: const Key('reglage-biometrie'),
      icon: dispo?.icone ?? Icons.fingerprint_rounded,
      title: 'Déverrouillage biométrique',
      description: switch (dispo) {
        null => 'Vérification de cet appareil…',
        BiometricAvailability(disponible: true, :final libelleAvecArticle) =>
          'Ouvrir avec $libelleAvecArticle',
        BiometricAvailability(:final raison?) => raison,
        _ => 'Cet appareil ne dispose pas de capteur biométrique',
      },
      onTap: utilisable ? () => _basculer(!_active) : null,
      trailing: InterrupteurReglage(value: _cible ?? _active, onChanged: utilisable ? _basculer : null),
    );
  }
}

Future<void> _aPropos(BuildContext context) => ouvrirFeuillePremium<void>(
      context,
      cle: const Key('feuille-a-propos'),
      titre: 'À propos',
      contenu: (feuille) => [
        CartePremium(
          child: Row(children: [
            const LogoApplication(hauteur: 36),
            const SizedBox(width: 14),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('Partenaire TMK',
                    style: Theme.of(feuille).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
                Text('© 2026 TMK', style: Theme.of(feuille).textTheme.bodySmall),
              ]),
            ),
          ]),
        ),
        const SizedBox(height: 10),
        CarteListe(children: [
          LignePremium(
            icone: Icons.description_outlined,
            titre: 'Licences',
            sousTitre: 'Logiciels libres utilisés par l\'application',
            trailing: const Icon(Icons.chevron_right_rounded),
            onTap: () {
              Navigator.pop(feuille);
              showLicensePage(
                context: context,
                applicationName: 'Partenaire TMK',
                applicationIcon: const LogoApplication(hauteur: 36),
                applicationLegalese: '© 2026 TMK',
              );
            },
          ),
        ]),
      ],
    );
