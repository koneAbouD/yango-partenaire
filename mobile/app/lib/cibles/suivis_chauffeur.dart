import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../core/providers/core_providers.dart';
import '../features/auth/presentation/providers/auth_controller.dart';
import '../features/auth/presentation/providers/etat_auth.dart';
import '../features/changement_numero/domain/entities/demande_numero.dart';
import '../features/changement_numero/presentation/providers/changement_numero_providers.dart';
import '../features/changement_numero/presentation/widgets/feuille_refus.dart';
import '../features/notification/presentation/providers/notification_providers.dart';
import '../features/notification/presentation/providers/push_providers.dart';
import 'routeur.dart';

/// Suit la session du téléphone : jeton déposé à l'ouverture d'une session chauffeur, liens différés tant que
/// l'application est sous clé, notification touchée ⇒ page des notifications. La déconnexion retire le jeton
/// (`AuthController.quitter` et `deconnecter`). Lu par l'application mobile seulement.
final cyclePushProvider = Provider<void>((ref) {
  final push = ref.watch(notificationsPushProvider);
  String? compteAttache;
  ref.listen<EtatAuth>(authControllerProvider, (_, etat) {
    switch (etat) {
      case Connecte(:final session):
        final compte = session.telephone ?? session.nom;
        if (session.estChauffeur && compteAttache != compte) {
          compteAttache = compte;
          unawaited(push.attacher(ref.read(pushRegistrarProvider)));
        }
        push.marquerPrete();
      case Verrouille(volontaire: true):
        // Déconnecté depuis les réglages : le jeton a été retiré, à redéposer à la réouverture.
        compteAttache = null;
        push.marquerVerrouillee();
      case Verrouille() || ChoixCode() || RepriseCode():
        push.marquerVerrouillee();
      case NonConnecte() || NouveauCodeDemande():
        compteAttache = null;
        push.marquerVerrouillee();
      case EtatInconnu():
        break;
    }
  });
  final abonnement = push.liens.listen((_) => ref.read(routeurProvider).go('/chauffeur/notifications'));
  ref.onDispose(abonnement.cancel);
});

/// Suit la demande de changement de numéro du chauffeur connecté (ADR 0037), sur toutes les pages. Relue à la réception
/// d'une notification, au retour dans l'application, et toutes les [_relectureNumero] tant qu'elle est ouverte (les
/// notifications peuvent être coupées). Un refus est annoncé une fois. Lu par l'application mobile seulement.
final suiviNumeroProvider = Provider<void>((ref) {
  final chauffeur =
      ref.watch(authControllerProvider.select((etat) => etat is Connecte && etat.session.estChauffeur));
  if (!chauffeur) return;

  Timer? relecture;
  var ferme = false;
  var annonce = false;

  Future<void> annoncer(DemandeNumero demande) async {
    final compte = ref.read(compteNotificationsProvider);
    if (compte == null || annonce) return;
    annonce = true;
    try {
      final vus = ref.read(refusVusProvider);
      if (await vus.dejaVu(compte, demande) || ferme) return;
      // Après l'ouverture de l'espace chauffeur : la feuille se pose sur la page affichée.
      await WidgetsBinding.instance.endOfFrame;
      if (ferme) return;
      final routeur = ref.read(routeurProvider);
      final context = routeur.routerDelegate.navigatorKey.currentContext;
      if (context == null || !context.mounted) return;
      final telephone = ref.read(sessionProvider).valueOrNull?.telephone;
      final reponse = ouvrirFeuilleRefus(context, demande, telephone: telephone);
      await vus.retenir(compte, demande);
      if (await reponse != true || ferme) return;
      if (routeur.routerDelegate.currentConfiguration.last.matchedLocation != '/chauffeur/numero') {
        unawaited(routeur.push('/chauffeur/numero'));
      }
    } finally {
      annonce = false;
    }
  }

  void relire() => ref.invalidate(maDemandeNumeroProvider);

  ref.listen(maDemandeNumeroProvider, (_, valeur) {
    if (valeur.isLoading || !valeur.hasValue) return;
    final demande = valeur.value;
    if (demande == null || !demande.ouverte) {
      relecture?.cancel();
      relecture = null;
    } else {
      relecture ??= Timer.periodic(_relectureNumero, (_) {
        final etat = WidgetsBinding.instance.lifecycleState;
        if (etat == null || etat == AppLifecycleState.resumed) relire();
      });
    }
    if (demande != null && demande.refusRecent(DateTime.now())) unawaited(annoncer(demande));
  }, fireImmediately: true);

  final recues = ref.watch(notificationsPushProvider).recues.listen((_) {
    relire();
    ref.invalidate(mesNotificationsProvider);
  });
  final retour = AppLifecycleListener(onResume: relire);
  ref.onDispose(() {
    ferme = true;
    relecture?.cancel();
    recues.cancel();
    retour.dispose();
  });
});

const _relectureNumero = Duration(seconds: 20);
