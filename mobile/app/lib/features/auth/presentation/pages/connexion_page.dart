import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/core_providers.dart';
import '../providers/auth_controller.dart';
import '../providers/etat_auth.dart';

/// Connexion, comme VTC Manager. Mobile : numéro de téléphone puis code reçu par WhatsApp (chauffeurs,
/// prospecteurs), ou identifiant et mot de passe. Back-office : identifiant et mot de passe.
class ConnexionPage extends ConsumerWidget {
  const ConnexionPage({super.key, required this.backoffice});

  final bool backoffice;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final etat = ref.watch(authControllerProvider);
    final session = ref.watch(sessionProvider).valueOrNull;
    final message = etat is NonConnecte ? etat.message : null;
    final sansAcces = session != null &&
        !session.estGestion &&
        (backoffice || (!session.estChauffeur && !session.estProspecteur));
    return Scaffold(
      body: Center(
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(24),
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 420),
            child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              const Icon(Icons.local_taxi, size: 72),
              const SizedBox(height: 16),
              Text(backoffice ? 'Back-office Partenaire' : 'Partenaire Yango',
                  textAlign: TextAlign.center, style: Theme.of(context).textTheme.headlineSmall),
              if (message != null) ...[
                const SizedBox(height: 16),
                Text(message,
                    key: const Key('erreur-connexion'),
                    textAlign: TextAlign.center,
                    style: TextStyle(color: Theme.of(context).colorScheme.error)),
              ],
              if (sansAcces) ...[
                const SizedBox(height: 16),
                Text('Ce compte n\'a pas accès à cet espace.',
                    textAlign: TextAlign.center, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                TextButton(
                    onPressed: () => ref.read(authControllerProvider.notifier).deconnecter(),
                    child: const Text('Changer de compte')),
              ] else if (backoffice)
                const _FormulaireMotDePasse()
              else
                const _FormulaireTelephone(),
            ]),
          ),
        ),
      ),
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

  Future<void> _demander() async {
    final numero = _telephone.text.trim();
    if (numero.replaceAll(RegExp(r'[^0-9]'), '').length < 10) {
      setState(() => _erreur = 'Saisissez les 10 chiffres de votre numéro.');
      return;
    }
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    try {
      await ref.read(authControllerProvider.notifier).demanderCode(numero);
      if (mounted) context.push('/connexion/code', extra: numero);
    } catch (e) {
      setState(() => _erreur = messageAuth(e));
    } finally {
      if (mounted) setState(() => _envoi = false);
    }
  }

  @override
  Widget build(BuildContext context) => Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        const SizedBox(height: 8),
        const Text('Chauffeur ou prospecteur : recevez un code de connexion par WhatsApp.',
            textAlign: TextAlign.center),
        const SizedBox(height: 24),
        TextField(
          key: const Key('champ-telephone-connexion'),
          controller: _telephone,
          keyboardType: TextInputType.phone,
          inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[0-9+ ]'))],
          decoration: InputDecoration(labelText: 'Numéro de téléphone', hintText: '07 00 00 00 00', errorText: _erreur),
          onSubmitted: (_) => _demander(),
        ),
        const SizedBox(height: 16),
        FilledButton.icon(
          key: const Key('bouton-recevoir-code'),
          onPressed: _envoi ? null : _demander,
          icon: _envoi
              ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
              : const Icon(Icons.chat_outlined),
          label: const Text('Recevoir le code par WhatsApp'),
          style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
        ),
        const SizedBox(height: 8),
        TextButton(
          key: const Key('lien-mot-de-passe'),
          onPressed: () => context.push('/connexion/mot-de-passe'),
          child: const Text('Se connecter avec un mot de passe'),
        ),
      ]);
}

/// Identifiant (nom, courriel ou numéro) et mot de passe ; utilisé seul au back-office et depuis le mobile.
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
        title: const Text('Mot de passe oublié'),
        content: TextField(
            controller: email,
            keyboardType: TextInputType.emailAddress,
            decoration: const InputDecoration(labelText: 'Courriel du compte')),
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
          const SizedBox(height: 24),
          TextField(
            key: const Key('champ-identifiant'),
            controller: _identifiant,
            autofillHints: const [AutofillHints.username],
            decoration: const InputDecoration(labelText: 'Identifiant, courriel ou téléphone'),
          ),
          const SizedBox(height: 12),
          TextField(
            key: const Key('champ-mot-de-passe'),
            controller: _motDePasse,
            obscureText: _masque,
            autofillHints: const [AutofillHints.password],
            onSubmitted: (_) => _connecter(),
            decoration: InputDecoration(
              labelText: 'Mot de passe',
              errorText: _erreur,
              suffixIcon: IconButton(
                tooltip: _masque ? 'Afficher' : 'Masquer',
                icon: Icon(_masque ? Icons.visibility_outlined : Icons.visibility_off_outlined),
                onPressed: () => setState(() => _masque = !_masque),
              ),
            ),
          ),
          const SizedBox(height: 16),
          FilledButton(
            key: const Key('bouton-connexion'),
            onPressed: _envoi ? null : _connecter,
            style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
            child: _envoi
                ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
                : const Text('Se connecter'),
          ),
          TextButton(onPressed: _motDePasseOublie, child: const Text('Mot de passe oublié ?')),
        ]),
      );
}

/// Connexion par mot de passe depuis le mobile (gestionnaires, chauffeurs ayant choisi un mot de passe).
class ConnexionMotDePassePage extends StatelessWidget {
  const ConnexionMotDePassePage({super.key});

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Connexion par mot de passe')),
        body: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 420), child: const _FormulaireMotDePasse()),
          ),
        ),
      );
}
