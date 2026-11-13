import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../providers/auth_controller.dart';

/// Saisie du code reçu par WhatsApp. En cas de succès, l'état d'authentification passe au choix (ou à la
/// reprise) du code d'accès et le routeur quitte cette page.
class CodeOtpPage extends ConsumerStatefulWidget {
  const CodeOtpPage({super.key, required this.telephone});

  final String telephone;

  @override
  ConsumerState<CodeOtpPage> createState() => _CodeOtpPageState();
}

class _CodeOtpPageState extends ConsumerState<CodeOtpPage> {
  final _code = TextEditingController();
  bool _envoi = false;
  String? _erreur;

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  Future<void> _verifier() async {
    if (_code.text.trim().length != 6) {
      setState(() => _erreur = 'Le code compte 6 chiffres.');
      return;
    }
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    try {
      await ref.read(authControllerProvider.notifier).verifierCode(widget.telephone, _code.text.trim());
    } catch (e) {
      if (mounted) setState(() => _erreur = messageAuth(e));
    } finally {
      if (mounted) setState(() => _envoi = false);
    }
  }

  Future<void> _renvoyer() async {
    final messager = ScaffoldMessenger.of(context);
    try {
      await ref.read(authControllerProvider.notifier).demanderCode(widget.telephone);
      messager.showSnackBar(const SnackBar(content: Text('Nouveau code envoyé par WhatsApp.')));
    } catch (e) {
      messager.showSnackBar(SnackBar(content: Text(messageAuth(e))));
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Code de connexion')),
        body: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 420),
              child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                const Icon(Icons.chat_outlined, size: 56),
                const SizedBox(height: 16),
                Text('Saisissez le code envoyé par WhatsApp au ${widget.telephone}.', textAlign: TextAlign.center),
                const SizedBox(height: 24),
                TextField(
                  key: const Key('champ-code-otp'),
                  controller: _code,
                  autofocus: true,
                  keyboardType: TextInputType.number,
                  autofillHints: const [AutofillHints.oneTimeCode],
                  maxLength: 6,
                  textAlign: TextAlign.center,
                  style: Theme.of(context).textTheme.headlineMedium?.copyWith(letterSpacing: 8),
                  inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                  decoration: InputDecoration(counterText: '', errorText: _erreur),
                  onChanged: (v) {
                    if (v.length == 6 && !_envoi) _verifier();
                  },
                ),
                const SizedBox(height: 16),
                FilledButton(
                  key: const Key('bouton-verifier-code'),
                  onPressed: _envoi ? null : _verifier,
                  style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
                  child: _envoi
                      ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
                      : const Text('Valider'),
                ),
                TextButton(onPressed: _envoi ? null : _renvoyer, child: const Text('Renvoyer un code')),
              ]),
            ),
          ),
        ),
      );
}
