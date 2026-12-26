import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'cibles/cible.dart';
import 'cibles/routeur.dart';
import 'core/theme/app_theme.dart';
import 'features/auth/presentation/providers/auth_controller.dart';

/// Application d'une [Cible], fournie par `cibleProvider`.
class ApplicationPartenaire extends ConsumerWidget {
  const ApplicationPartenaire({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final cible = ref.watch(cibleProvider);
    final backoffice = cible.backoffice;
    for (final suivi in cible.espaces.expand((e) => e.suivis)) {
      ref.watch(suivi);
    }
    return MaterialApp.router(
        title: cible.titre,
        debugShowCheckedModeBanner: false,
        routerConfig: ref.watch(routeurProvider),
        locale: const Locale('fr'),
        supportedLocales: const [Locale('fr')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        // Back-office web : thème de gestion, clair ou sombre selon le système.
        theme: backoffice ? AppTheme.gestion(Brightness.light) : AppTheme.clair(),
        darkTheme: backoffice ? AppTheme.gestion(Brightness.dark) : null,
        // Chaque toucher réarme le compteur d'inactivité de la session (verrouillage au bout de 15 min).
        builder: (context, enfant) => Listener(
          behavior: HitTestBehavior.translucent,
          onPointerDown: (_) => ref.read(gestionnaireSessionProvider).activite(),
          child: enfant,
        ),
      );
  }
}
