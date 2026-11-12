import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/providers/core_providers.dart';
import '../../../../core/widgets/actions.dart';

class ConnexionPage extends ConsumerStatefulWidget {
  const ConnexionPage({super.key, required this.backoffice});

  final bool backoffice;

  @override
  ConsumerState<ConnexionPage> createState() => _ConnexionPageState();
}

class _ConnexionPageState extends ConsumerState<ConnexionPage> {
  bool _enCours = false;

  Future<void> _connecter() async {
    setState(() => _enCours = true);
    await executer(context, () => ref.read(authRepositoryProvider).connecter());
    if (mounted) setState(() => _enCours = false);
  }

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider).valueOrNull;
    final sansAcces = session != null &&
        !session.estGestion &&
        (widget.backoffice || (!session.estChauffeur && !session.estProspecteur));
    return Scaffold(
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 420),
          child: Padding(
            padding: const EdgeInsets.all(24),
            child: Column(mainAxisSize: MainAxisSize.min, children: [
              const Icon(Icons.local_taxi, size: 72),
              const SizedBox(height: 16),
              Text(widget.backoffice ? 'Back-office Partenaire' : 'Partenaire Yango',
                  style: Theme.of(context).textTheme.headlineSmall),
              const SizedBox(height: 8),
              Text(
                widget.backoffice
                    ? 'Connectez-vous avec votre compte gestionnaire.'
                    : 'Connectez-vous avec votre numéro de téléphone : vous recevrez un code par SMS.',
                textAlign: TextAlign.center,
              ),
              if (ref.watch(authRepositoryProvider).erreurInitialisation case final erreur?) ...[
                const SizedBox(height: 16),
                Text(erreur,
                    key: const Key('erreur-connexion'),
                    textAlign: TextAlign.center,
                    style: TextStyle(color: Theme.of(context).colorScheme.error)),
              ],
              if (sansAcces) ...[
                const SizedBox(height: 16),
                Text('Ce compte n\'a pas accès à cet espace.',
                    style: TextStyle(color: Theme.of(context).colorScheme.error)),
                TextButton(onPressed: () => ref.read(authRepositoryProvider).deconnecter(), child: const Text('Changer de compte')),
              ],
              const SizedBox(height: 24),
              FilledButton(
                onPressed: _enCours || sansAcces ? null : _connecter,
                style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
                child: _enCours
                    ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Text('Se connecter'),
              ),
            ]),
          ),
        ),
      ),
    );
  }
}
