import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../providers/auth_controller.dart';
import '../providers/etat_auth.dart';
import '../widgets/ui_auth.dart';

/// Connexion. Mobile : numéro de téléphone du chauffeur ou du prospecteur, vérifié par le backend, puis choix
/// du code d'accès (ADR 0015) ; pas de connexion par mot de passe. Back-office : identifiant et mot de passe.
class ConnexionPage extends ConsumerWidget {
  const ConnexionPage({super.key, required this.backoffice});

  final bool backoffice;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final etat = ref.watch(authControllerProvider);
    final session = ref.watch(sessionProvider).valueOrNull;
    final message = etat is NonConnecte ? etat.message : null;
    final sansAcces =
        session != null && !session.estGestion && (backoffice || (!session.estChauffeur && !session.estProspecteur));
    return Scaffold(
      body: CorpsAuth(children: [
        EnTeteAuth(
          titre: backoffice ? 'Back-office Partenaire' : 'Bienvenue',
          sousTitre: backoffice
              ? 'Connectez-vous avec votre identifiant et votre mot de passe.'
              : 'Veuillez saisir votre numéro de téléphone afin de vous identifier.',
        ),
        const SizedBox(height: 28),
        if (message != null) ...[
          BandeauAuth(key: const Key('erreur-connexion'), message: message),
          const SizedBox(height: 16),
        ],
        if (sansAcces)
          CarteAuth(children: [
            const BandeauAuth(message: 'Ce compte n\'a pas accès à cet espace.'),
            const SizedBox(height: 16),
            BoutonAuth(
              libelle: 'Changer de compte',
              onPressed: () => ref.read(authControllerProvider.notifier).deconnecter(),
            ),
          ])
        else if (backoffice)
          const _FormulaireMotDePasse()
        else
          const _FormulaireTelephone(),
        const SizedBox(height: 32),
        const PiedAuth(),
      ]),
    );
  }
}

class _FormulaireTelephone extends ConsumerStatefulWidget {
  const _FormulaireTelephone();

  @override
  ConsumerState<_FormulaireTelephone> createState() => _FormulaireTelephoneState();
}

class _FormulaireTelephoneState extends ConsumerState<_FormulaireTelephone> {
  final _telephone = TextEditingController();
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    _telephone.dispose();
    super.dispose();
  }

  /// Le backend vérifie le numéro ; l'état passe ensuite au choix (ou à la reprise) du code d'accès.
  Future<void> _continuer() async {
    // Seuls les chiffres partent au backend ; le champ n'en accepte que 10 (FormateurTelephone).
    final numero = _telephone.text.replaceAll(RegExp(r'[^0-9]'), '');
    if (numero.length != FormateurTelephone.chiffres) {
      setState(() => _erreur = 'Saisissez les 10 chiffres de votre numéro.');
      return;
    }
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    try {
      final demande = await ref.read(authControllerProvider.notifier).connecterParTelephone(numero);
      // Nouveau téléphone : la connexion attend la validation d'un tiers (ADR 0017).
      if (demande != null && mounted) context.push('/connexion/validation', extra: demande);
    } catch (e) {
      if (mounted) setState(() => _erreur = messageAuth(e));
    } finally {
      if (mounted) setState(() => _envoi = false);
    }
  }

  @override
  Widget build(BuildContext context) => Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        CarteAuth(children: [
          const LibelleChampAuth('Numéro de téléphone'),
          TextField(
            key: const Key('champ-telephone-connexion'),
            controller: _telephone,
            keyboardType: TextInputType.phone,
            textInputAction: TextInputAction.done,
            autofillHints: const [AutofillHints.telephoneNumber],
            inputFormatters: [FormateurTelephone()],
            style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w600, letterSpacing: 1),
            decoration: decorationChampAuth(
              context,
              hint: '07 00 00 00 00',
              icone: Icons.phone_iphone_rounded,
              erreur: _erreur,
            ),
            onSubmitted: (_) => _envoi ? null : _continuer(),
          ),
          const SizedBox(height: 20),
          BoutonAuth(
            key: const Key('bouton-continuer'),
            libelle: 'Continuer',
            icone: Icons.arrow_forward_rounded,
            occupe: _envoi,
            onPressed: _continuer,
          ),
        ]),
      ]);
}

/// Identifiant (nom, courriel ou numéro) et mot de passe : back-office seulement.
class _FormulaireMotDePasse extends ConsumerStatefulWidget {
  const _FormulaireMotDePasse();

  @override
  ConsumerState<_FormulaireMotDePasse> createState() => _FormulaireMotDePasseState();
}

class _FormulaireMotDePasseState extends ConsumerState<_FormulaireMotDePasse> {
  final _identifiant = TextEditingController();
  final _motDePasse = TextEditingController();
  bool _envoi = false;
  bool _masque = true;
  String? _erreur;

  @override
  void dispose() {
    _identifiant.dispose();
    _motDePasse.dispose();
    super.dispose();
  }

  Future<void> _connecter() async {
    if (_identifiant.text.trim().isEmpty || _motDePasse.text.isEmpty) {
      setState(() => _erreur = 'Renseignez l\'identifiant et le mot de passe.');
      return;
    }
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    try {
      await ref.read(authControllerProvider.notifier).connecter(_identifiant.text.trim(), _motDePasse.text);
    } catch (e) {
      if (mounted) setState(() => _erreur = messageAuth(e));
    } finally {
      if (mounted) setState(() => _envoi = false);
    }
  }

  Future<void> _motDePasseOublie() async {
    final email = TextEditingController(text: _identifiant.text.contains('@') ? _identifiant.text.trim() : '');
    final saisi = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.mark_email_unread_outlined),
        title: const Text('Mot de passe oublié'),
        content: TextField(
          controller: email,
          keyboardType: TextInputType.emailAddress,
          decoration: decorationChampAuth(context, hint: 'Courriel du compte', icone: Icons.alternate_email_rounded),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, email.text.trim()), child: const Text('Envoyer')),
        ],
      ),
    );
    if (saisi == null || saisi.isEmpty || !mounted) return;
    final messager = ScaffoldMessenger.of(context);
    try {
      await ref.read(authControllerProvider.notifier).motDePasseOublie(saisi);
      messager.showSnackBar(const SnackBar(
          content: Text('Si un compte correspond à cette adresse, un courriel de réinitialisation a été envoyé.')));
    } catch (e) {
      messager.showSnackBar(SnackBar(content: Text(messageAuth(e))));
    }
  }

  @override
  Widget build(BuildContext context) => AutofillGroup(
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          CarteAuth(children: [
            const LibelleChampAuth('Identifiant'),
            TextField(
              key: const Key('champ-identifiant'),
              controller: _identifiant,
              textInputAction: TextInputAction.next,
              autofillHints: const [AutofillHints.username],
              decoration:
                  decorationChampAuth(context, hint: 'Nom, courriel ou téléphone', icone: Icons.person_outline_rounded),
            ),
            const SizedBox(height: 16),
            const LibelleChampAuth('Mot de passe'),
            TextField(
              key: const Key('champ-mot-de-passe'),
              controller: _motDePasse,
              obscureText: _masque,
              autofillHints: const [AutofillHints.password],
              onSubmitted: (_) => _envoi ? null : _connecter(),
              decoration: decorationChampAuth(
                context,
                hint: '••••••••••',
                icone: Icons.lock_outline_rounded,
                erreur: _erreur,
                suffixe: IconButton(
                  tooltip: _masque ? 'Afficher' : 'Masquer',
                  icon: Icon(_masque ? Icons.visibility_outlined : Icons.visibility_off_outlined),
                  onPressed: () => setState(() => _masque = !_masque),
                ),
              ),
            ),
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(
                onPressed: _motDePasseOublie,
                style: TextButton.styleFrom(textStyle: const TextStyle(fontWeight: FontWeight.w600)),
                child: const Text('Mot de passe oublié ?'),
              ),
            ),
            const SizedBox(height: 4),
            BoutonAuth(
              key: const Key('bouton-connexion'),
              libelle: 'Se connecter',
              occupe: _envoi,
              onPressed: _connecter,
            ),
          ]),
        ]),
      );
}

/// Numéro ivoirien à 10 chiffres : tout autre caractère est refusé, la saisie s'arrête au dixième chiffre, un
/// numéro collé avec l'indicatif est ramené aux 10 chiffres locaux, et le numéro s'affiche par paires
/// (« 07 01 02 03 04 ») pour être relu d'un coup d'œil.
class FormateurTelephone extends TextInputFormatter {
  static const chiffres = 10;

  @override
  TextEditingValue formatEditUpdate(TextEditingValue ancien, TextEditingValue nouveau) {
    var numero = nouveau.text.replaceAll(RegExp(r'[^0-9]'), '');
    // Numéro collé avec l'indicatif (+225 ou 00225) : on garde les 10 chiffres locaux.
    if (numero.length > chiffres && numero.startsWith('00225')) numero = numero.substring(5);
    if (numero.length > chiffres && numero.startsWith('225')) numero = numero.substring(3);
    if (numero.length > chiffres) numero = numero.substring(0, chiffres);
    final paires = StringBuffer();
    for (var i = 0; i < numero.length; i++) {
      if (i > 0 && i.isEven) paires.write(' ');
      paires.write(numero[i]);
    }
    final texte = paires.toString();
    return TextEditingValue(text: texte, selection: TextSelection.collapsed(offset: texte.length));
  }
}
