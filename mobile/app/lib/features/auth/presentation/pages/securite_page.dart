import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/providers/core_providers.dart';
import '../providers/auth_controller.dart';
import 'choix_code_page.dart';

/// Réglages de connexion : code d'accès, biométrie et — pour les chauffeurs et prospecteurs — mot de passe
/// pour se connecter sans attendre de code WhatsApp.
class SecuritePage extends ConsumerStatefulWidget {
  const SecuritePage({super.key});

  @override
  ConsumerState<SecuritePage> createState() => _SecuritePageState();
}

class _SecuritePageState extends ConsumerState<SecuritePage> {
  BiometricAvailability? _dispo;
  bool _active = false;

  @override
  void initState() {
    super.initState();
    _charger();
  }

  Future<void> _charger() async {
    final auth = ref.read(authControllerProvider.notifier);
    final dispo = await auth.disponibiliteBiometrie();
    final active = await auth.biometrieActive();
    if (mounted) {
      setState(() {
        _dispo = dispo;
        _active = active;
      });
    }
  }

  Future<void> _basculerBiometrie(bool activer) async {
    final auth = ref.read(authControllerProvider.notifier);
    if (activer) {
      final erreur = await auth.activerBiometrie();
      if (erreur != null && mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(erreur)));
    } else {
      await auth.desactiverBiometrie();
    }
    await _charger();
  }

  Future<void> _motDePasse() async {
    final saisie = TextEditingController();
    final mdp = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Mot de passe'),
        content: TextField(
          key: const Key('champ-nouveau-mot-de-passe'),
          controller: saisie,
          obscureText: true,
          decoration: const InputDecoration(
              labelText: 'Nouveau mot de passe', helperText: 'Au moins 10 caractères, différent de votre numéro'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
          FilledButton(onPressed: () => Navigator.pop(context, saisie.text), child: const Text('Enregistrer')),
        ],
      ),
    );
    if (mdp == null || !mounted) return;
    final messager = ScaffoldMessenger.of(context);
    try {
      await ref.read(authControllerProvider.notifier).definirMotDePasse(mdp);
      messager.showSnackBar(const SnackBar(
          content: Text('Mot de passe enregistré : connexion possible avec votre numéro et ce mot de passe.')));
    } catch (e) {
      messager.showSnackBar(SnackBar(content: Text(messageAuth(e))));
    }
  }

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider).valueOrNull;
    final dispo = _dispo;
    return Scaffold(
      appBar: AppBar(title: const Text('Connexion et sécurité')),
      body: ListView(children: [
        ListTile(
          leading: const Icon(Icons.pin_outlined),
          title: const Text('Changer le code d\'accès'),
          onTap: () async {
            final change = await Navigator.of(context)
                .push<bool>(MaterialPageRoute(builder: (_) => const ChoixCodePage(changement: true)));
            if (change == true && context.mounted) {
              ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Code d\'accès modifié.')));
            }
          },
        ),
        if (dispo != null && dispo.disponible)
          SwitchListTile(
            secondary: Icon(dispo.icone),
            title: Text('Déverrouiller avec ${dispo.libelleAvecArticle}'),
            value: _active,
            onChanged: _basculerBiometrie,
          ),
        if (session != null && (session.estChauffeur || session.estProspecteur))
          ListTile(
            key: const Key('reglage-mot-de-passe'),
            leading: const Icon(Icons.password),
            title: const Text('Choisir un mot de passe'),
            subtitle: const Text('Pour vous connecter sans attendre de code WhatsApp'),
            onTap: _motDePasse,
          ),
        ListTile(
          leading: const Icon(Icons.lock_outline),
          title: const Text('Verrouiller maintenant'),
          onTap: () => ref.read(authControllerProvider.notifier).verrouiller(),
        ),
      ]),
    );
  }
}
