import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:fpdart/fpdart.dart';
import 'package:tmk_pin/tmk_pin.dart';

import '../../../../core/error/failure.dart';
import '../../../../core/network/api_client.dart';
import '../../../../core/network/gestionnaire_session.dart';
import '../../../../core/providers/core_providers.dart';
import '../../../../core/storage/stockage_jetons.dart';
import '../../data/datasources/auth_remote_datasource.dart';
import '../../data/repositories_impl/auth_repository_impl.dart';
import '../../domain/entities/jetons.dart';
import '../../domain/entities/resultat_connexion.dart';
import '../../domain/entities/session.dart';
import '../../domain/repositories/auth_repository.dart';
import '../../../notification/presentation/providers/push_providers.dart';
import 'etat_auth.dart';

// ── Datasource → Repository ───────────────────────────────────────────────────

final authRepositoryProvider = Provider<AuthRepository>((ref) => AuthRepositoryImpl(
    AuthRemoteDatasource(ApiClient(ref.watch(dioPublicProvider)))));

/// Code d'accès local (paquet `tmk_pin`, repris de VTC Manager).
final pinServiceProvider = Provider<PinService>((_) => PinService(const PinStore(SecureKeyValueStore())));

final biometricServiceProvider = Provider<BiometricService>((_) => BiometricService());

final gestionnaireSessionProvider = Provider<GestionnaireSession>((ref) {
  final gestionnaire = GestionnaireSession(rafraichir: () => ref.read(authControllerProvider.notifier).rafraichir());
  ref.onDispose(gestionnaire.arreter);
  return gestionnaire;
});

final authControllerProvider = NotifierProvider<AuthController, EtatAuth>(AuthController.new);

/// Pilote la session, comme l'`AuthController` de VTC Manager : connexion par numéro (chauffeurs et prospecteurs, ADR 0015)
/// ou mot de passe,
/// jetons dans le stockage sécurisé, rafraîchissement, et — sur mobile — code d'accès et biométrie pour rouvrir
/// une session sans repasser par la connexion. Les erreurs sont levées en [Failure] pour les pages.
class AuthController extends Notifier<EtatAuth> {
  late AuthRepository _depot;
  late StockageJetons _stockage;
  late PinService _code;
  late BiometricService _biometrie;
  late GestionnaireSession _session;
  late bool _avecCode;

  StreamSubscription<RaisonVerrouillage>? _abonnement;
  Completer<bool>? _rafraichissementEnCours;

  /// Au-delà, le déverrouillage rend la main plutôt que de laisser un écran qui tourne.
  static const _delaiReouverture = Duration(seconds: 8);

  /// Le coffre du code range le jeton de la session d'appareil (ADR 0029), préfixé, sinon — connexion par mot de
  /// passe, session hors ligne Keycloak — le jeton de rafraîchissement.
  static const _prefixeAppareil = 'appareil:';

  @override
  EtatAuth build() {
    _depot = ref.watch(authRepositoryProvider);
    _stockage = ref.watch(stockageJetonsProvider);
    _code = ref.watch(pinServiceProvider);
    _biometrie = ref.watch(biometricServiceProvider);
    _session = ref.watch(gestionnaireSessionProvider);
    _avecCode = ref.watch(configProvider).codeAcces;
    _abonnement = _session.verrouillages.listen((raison) => unawaited(_surVerrouillage(raison)));
    ref.onDispose(() => _abonnement?.cancel());
    Future.microtask(demarrer);
    return const EtatInconnu();
  }

  /// Session de l'utilisateur connecté (jeton d'accès en mémoire), `null` sinon.
  Session? get session => switch (state) { Connecte(:final session) => session, _ => null };

  // ── Démarrage ─────────────────────────────────────────────────────────────

  Future<void> demarrer() async {
    if (state is! EtatInconnu) return;
    // Nouveau code demandé, application relancée : l'attente de l'administrateur reprend.
    if (_avecCode) {
      final conservee = await _demandeCodeConservee();
      if (conservee != null) {
        await _code.reset();
        await _stockage.effacer();
        state = NouveauCodeDemande(demande: conservee.$2);
        return;
      }
    }
    // Un code configuré prime : le coffre chiffré fait foi, les jetons en clair ne survivent pas à la session.
    // Sauf après une déconnexion volontaire : le jeton du coffre est révoqué, il n'y a rien à rouvrir.
    if (_avecCode && await _code.isConfigured() && !await _stockage.deconnexionVolontaire()) {
      await _stockage.effacer();
      state = Verrouille(nom: await _code.displayName());
      return;
    }
    final rafraichissement = await _stockage.jetonRafraichissement();
    final acces = await _stockage.jetonAcces();
    if (rafraichissement == null || rafraichissement.isEmpty || acces == null) {
      state = const NonConnecte();
      return;
    }
    if (_avecCode) {
      // Application fermée pendant le choix (ou la reprise) du code : la session est ouverte, le code reste dû.
      _session.demarrer(expirationAcces: await _stockage.expirationAcces());
      final nom = _nomSalutation(acces);
      state = await _code.isConfigured() ? RepriseCode(nom: nom) : ChoixCode(nom: nom);
      return;
    }
    // Back-office : la session reprend tant que le jeton de rafraîchissement est valable.
    state = await rafraichir() ? Connecte(Session.depuisJeton((await _stockage.jetonAcces())!)) : const NonConnecte();
    if (state is Connecte) _session.demarrer(expirationAcces: await _stockage.expirationAcces(), surveillerCycleDeVie: false);
  }

  // ── Connexion ─────────────────────────────────────────────────────────────

  /// Ouvre la session si ce téléphone est déjà validé pour ce numéro ; sinon renvoie la demande à faire valider
  /// par le prospecteur, le superviseur ou la gestion (ADR 0017). Après un code oublié, un administrateur valide : l'état
  /// passe alors à [NouveauCodeDemande] (ADR 0041).
  Future<DemandeValidation?> connecterParTelephone(String telephone) async {
    if (await _stockage.codeOublie()) {
      await _demanderCode(telephone);
      return null;
    }
    final appareilId = await _stockage.identifiantAppareil();
    return _issue((await _depot.connecterParTelephone(telephone, appareilId, _libelleAppareil()))
        .getOrElse((f) => throw f));
  }

  /// `true` quand la demande, acceptée, a ouvert la session ; `false` tant qu'elle attend. Un refus ou une
  /// expiration est levé en [Failure].
  Future<bool> suivreDemande(DemandeValidation demande) async =>
      await _issue((await _depot.suivreDemande(demande)).getOrElse((f) => throw f)) == null;

  Future<DemandeValidation?> _issue(ResultatConnexion resultat) async {
    switch (resultat) {
      case SessionOuverte(:final jetons):
        await _ouvrir(jetons);
        return null;
      case ValidationAttendue(:final demande):
        return demande;
    }
  }

  /// Libellé montré au valideur pour reconnaître le téléphone.
  static String _libelleAppareil() => kIsWeb
      ? 'Navigateur'
      : switch (defaultTargetPlatform) {
          TargetPlatform.android => 'Android',
          TargetPlatform.iOS => 'iPhone',
          _ => 'Autre appareil',
        };

  Future<void> connecter(String identifiant, String motDePasse) async =>
      _ouvrir((await _depot.connecter(identifiant, motDePasse)).getOrElse((f) => throw f));

  Future<void> motDePasseOublie(String email) async => (await _depot.motDePasseOublie(email)).getOrElse((f) => throw f);

  Future<void> _ouvrir(Jetons jetons) async {
    await _enregistrer(jetons);
    // Session accordée : un nouveau code peut être choisi.
    await _codeAccorde();
    final session = Session.depuisJeton(jetons.jetonAcces);
    if (!_avecCode) {
      _session.demarrer(expirationAcces: await _stockage.expirationAcces(), surveillerCycleDeVie: false);
      state = Connecte(session);
      return;
    }
    // Un code rattaché à un autre compte n'a rien à faire ici.
    await _code.resetIfOtherAccount(_compte(jetons.jetonAcces));
    _session.demarrer(expirationAcces: await _stockage.expirationAcces());
    final nom = _nomSalutation(jetons.jetonAcces);
    final configure = await _code.isConfigured();
    // Prénom de l'écran de verrouillage à jour (un compte a pu changer de nom depuis le choix du code).
    if (configure) await _code.saveDisplayName(nom);
    // Le code est le seul chemin de retour dans l'application : redemandé s'il existe, à choisir sinon.
    state = configure ? RepriseCode(nom: nom) : ChoixCode(nom: nom);
  }

  /// Accord donné, ou code retrouvé : plus aucune demande de nouveau code n'est due.
  Future<void> _codeAccorde() async {
    await _stockage.marquerCodeOublie(false);
    await _stockage.enregistrerDemandeCode(null);
  }

  static String _compte(String jetonAcces) => JwtClaims.parse(jetonAcces).preferredUsername ?? '';

  /// Nom des écrans de code : premier prénom puis nom, sinon le nom retenu par `tmk_pin`.
  static String? _nomSalutation(String jetonAcces) =>
      Session.salutationDuJeton(jetonAcces) ?? DisplayName.resolve(accessToken: jetonAcces);

  /// « Se déconnecter » dans l'application : retour à la saisie du code, d'où une seconde déconnexion ramène au numéro.
  /// Le téléphone ne reçoit plus de notifications jusqu'à la réouverture. Sans code (back-office), déconnexion complète.
  Future<void> quitter() async {
    if (!_avecCode || !await _code.isConfigured()) return deconnecter();
    await _detacherNotifications();
    await verrouiller(volontaire: true);
  }

  /// Avant la fermeture : la requête a besoin de la session. Hors ligne, elle ne retient pas l'utilisateur.
  Future<void> _detacherNotifications() =>
      ref.read(notificationsPushProvider).detacher().timeout(const Duration(seconds: 3), onTimeout: () {});

  /// Déconnexion complète : retour à la saisie du numéro (ou de l'identifiant).
  Future<void> deconnecter() async {
    await _detacherNotifications();
    _session.arreter();
    // Le code survit à la déconnexion : la prochaine connexion le redemandera. Seul « code oublié » l'efface.
    _code.lock();
    final rafraichissement = await _stockage.jetonRafraichissement();
    final appareil = await _stockage.jetonAppareil();
    if (rafraichissement != null) unawaited(_depot.deconnecter(rafraichissement, jetonAppareil: appareil));
    await _stockage.effacer();
    await _stockage.marquerDeconnexionVolontaire(true);
    state = const NonConnecte();
  }

  Future<void> _enregistrer(Jetons jetons) => _stockage.enregistrer(
      jetonAcces: jetons.jetonAcces,
      jetonRafraichissement: jetons.jetonRafraichissement,
      expireDans: jetons.expireDans,
      jetonAppareil: jetons.jetonAppareil);

  /// Ce que le coffre doit conserver pour la session en cours : le jeton d'appareil s'il existe.
  Future<String?> _contenuCoffre() async {
    final appareil = await _stockage.jetonAppareil();
    if (appareil != null && appareil.isNotEmpty) return '$_prefixeAppareil$appareil';
    final rafraichissement = await _stockage.jetonRafraichissement();
    return rafraichissement == null || rafraichissement.isEmpty ? null : rafraichissement;
  }

  // ── Rafraîchissement (unique en vol, partagé par tous les appelants) ─────

  /// Renouvelle les jetons. `false` sans rien effacer sur une panne passagère (réseau, serveur) ; sur un refus
  /// du serveur, la session est perdue : sous clé si un code existe, sinon retour à la connexion.
  Future<bool> rafraichir() {
    final enCours = _rafraichissementEnCours;
    if (enCours != null) return enCours.future;
    final completer = Completer<bool>();
    _rafraichissementEnCours = completer;
    _rafraichir().then(completer.complete, onError: (_) => completer.complete(false)).whenComplete(
        () => _rafraichissementEnCours = null);
    return completer.future;
  }

  Future<bool> _rafraichir() async {
    final jeton = await _stockage.jetonRafraichissement();
    if (jeton == null || jeton.isEmpty) return false;
    final resultat = await _depot.rafraichir(jeton);
    return resultat.match((echec) async {
      if (echec is AuthFailure) {
        echec.definitif
            ? await sessionFermee(echec.message)
            : await _sessionPerdue('Votre session a expiré. Veuillez vous reconnecter.');
      }
      return false;
    }, (jetons) async {
      await _enregistrer(jetons);
      final nouveau = jetons.jetonRafraichissement;
      // Tant que la session est déverrouillée, le coffre suit le nouveau jeton — sauf s'il garde le jeton
      // d'appareil, qui seul survit aux délais de session Keycloak.
      if (_avecCode && nouveau != null && nouveau.isNotEmpty && await _stockage.jetonAppareil() == null) {
        await _code.updateRefreshToken(nouveau);
      }
      if (state is Connecte) state = Connecte(Session.depuisJeton(jetons.jetonAcces));
      _session.planifierRafraichissement(await _stockage.expirationAcces());
      return true;
    });
  }

  Future<void> _sessionPerdue(String message) async {
    _session.arreter();
    await _stockage.effacer();
    if (state is Verrouille || state is NonConnecte) return;
    if (_avecCode && await _code.isConfigured()) {
      _code.lock();
      state = Verrouille(nom: await _code.displayName(), message: message);
      return;
    }
    state = NonConnecte(message);
  }

  // ── Verrouillage ──────────────────────────────────────────────────────────

  Future<void> _surVerrouillage(RaisonVerrouillage raison) async {
    if (state is! Connecte) return;
    if (await _code.isConfigured()) {
      await verrouiller(
          message: raison == RaisonVerrouillage.inactivite ? 'Session verrouillée après une période d\'inactivité.' : null);
      return;
    }
    await _stockage.effacer();
    state = NonConnecte(raison == RaisonVerrouillage.inactivite ? 'Vous avez été déconnecté pour inactivité.' : null);
  }

  /// Remet la session sous clé : les jetons en clair sont effacés, seul le coffre chiffré subsiste.
  Future<void> verrouiller({String? message, bool volontaire = false}) async {
    _session.arreter();
    _code.lock();
    await _stockage.effacer();
    state = Verrouille(nom: await _code.displayName(), message: message, volontaire: volontaire);
  }

  // ── Code d'accès ──────────────────────────────────────────────────────────

  Future<bool> codeConfigure() => _code.isConfigured();

  /// Installe le code et entre dans l'application (l'accueil propose ensuite la biométrie). Renvoie un message
  /// d'erreur, ou `null`.
  Future<String?> configurerCode(String code) async {
    final invalide = PinService.validate(code);
    if (invalide != null) return invalide;
    final rafraichissement = await _stockage.jetonRafraichissement();
    final acces = await _stockage.jetonAcces();
    if (rafraichissement == null || rafraichissement.isEmpty || acces == null) {
      return 'Session introuvable. Reconnectez-vous pour choisir un code.';
    }
    await _code.configure(
        code: code,
        refreshToken: (await _contenuCoffre())!,
        account: _compte(acces),
        displayName: _nomSalutation(acces));
    await _stockage.marquerDeconnexionVolontaire(false);
    state = Connecte(Session.depuisJeton(acces));
    return null;
  }

  Future<String?> changerCode({required String actuel, required String nouveau}) async {
    final invalide = PinService.validate(nouveau);
    if (invalide != null) return invalide;
    return await _code.changeCode(currentCode: actuel, newCode: nouveau) ? null : 'Code actuel incorrect.';
  }

  Future<IssueDeverrouillage> deverrouiller(String code) async {
    // Lu avant l'essai : le dernier code faux efface aussi le compte.
    final numero = await _numeroDuCode();
    return _apresCoffre(await _code.unlock(code), numero);
  }

  /// Déverrouillage biométrique : un refus de l'OS ne coûte aucun essai du code, mais la temporisation du code
  /// reste opposable (sinon la biométrie la contournerait).
  Future<IssueDeverrouillage> deverrouillerParBiometrie({void Function()? siAccepte}) async {
    final attente = await _code.throttleRemaining();
    if (attente != null) return Patienter(attente);
    final dispo = await _biometrie.availability();
    if (!dispo.disponible) {
      await _code.disableBiometrics();
      return BiometrieEchouee(dispo.raison);
    }
    final reponse = await _session.sortieAttendue(
        () => _biometrie.authenticate(raison: 'Confirmez votre identité pour rouvrir l\'application.'));
    switch (reponse) {
      case BiometricDismissed():
        return const BiometrieEchouee();
      case BiometricUnavailable(:final message, :final definitif):
        if (definitif) await _code.disableBiometrics();
        return BiometrieEchouee(message);
      case BiometricAccepted():
        siAccepte?.call();
        final numero = await _numeroDuCode();
        final resultat = await _code.unlockWithBiometrics();
        if (resultat == null) {
          return const BiometrieEchouee('Le déverrouillage biométrique a été réinitialisé. Saisissez votre code.');
        }
        return _apresCoffre(resultat, numero);
    }
  }

  Future<IssueDeverrouillage> _apresCoffre(UnlockResult resultat, String? numero) async {
    switch (resultat) {
      case UnlockFailure(:final remainingAttempts):
        return CodeFaux(remainingAttempts);
      case UnlockThrottled(:final remaining):
        return Patienter(remaining);
      case UnlockExhausted():
        await _codePerdu(numero);
        return const ReconnexionRequise();
      case UnlockSuccess(:final refreshToken):
        final reponse = await _rouvrir(refreshToken);
        return reponse.match((echec) async {
          _code.lock();
          await _stockage.effacer();
          if (echec is! AuthFailure) {
            // Réseau ou serveur : rien n'est perdu, le coffre reste intact et le code resservira.
            state = Verrouille(nom: await _code.displayName());
            return HorsLigne(echec is NetworkFailure
                ? 'Pas de connexion. Vérifiez votre réseau, puis réessayez.'
                : 'Service momentanément indisponible. Réessayez dans un instant.');
          }
          // Session fermée par le serveur (expirée, révoquée) : le code reste celui de l'utilisateur, la
          // reconnexion le redemandera.
          await _stockage.marquerDeconnexionVolontaire(true);
          state = NonConnecte(echec.message);
          return const ReconnexionRequise();
        }, (jetons) async {
          await _enregistrer(jetons);
          final contenu = await _contenuCoffre();
          // Nouveau jeton d'appareil : le coffre le prend à la place de l'ancien (la clé est en mémoire).
          if (contenu != null && contenu != refreshToken) await _code.updateRefreshToken(contenu);
          await _codeAccorde();
          await _code.saveDisplayName(_nomSalutation(jetons.jetonAcces));
          _session.demarrer(expirationAcces: await _stockage.expirationAcces());
          state = Connecte(Session.depuisJeton(jetons.jetonAcces));
          return const Deverrouille();
        });
    }
  }

  /// Session d'appareil en cours, qui prouve au serveur que l'appel vient de ce téléphone autorisé (ADR 0037) ;
  /// `null` si la session ne vient pas d'une connexion par numéro.
  Future<SessionAppareil?> sessionAppareil() async {
    final jeton = await _stockage.jetonAppareil();
    if (jeton == null || jeton.isEmpty) return null;
    return SessionAppareil(jeton: jeton, appareilId: await _stockage.identifiantAppareil());
  }

  /// Le serveur a fermé la session pour de bon : numéro du compte changé (ADR 0037), ou compte ouvert sur un autre
  /// téléphone (ADR 0042). Retour à la saisie du numéro, avec l'explication.
  Future<void> sessionFermee(String message) async {
    if (state is! Connecte) return;
    _session.arreter();
    _code.lock();
    await _stockage.effacer();
    await _stockage.marquerDeconnexionVolontaire(true);
    state = NonConnecte(message);
  }

  /// Rouvre la session à partir du contenu du coffre : jeton d'appareil (ADR 0029), sinon jeton de
  /// rafraîchissement d'une session hors ligne.
  Future<Either<Failure, Jetons>> _rouvrir(String contenuCoffre) async {
    final Future<Either<Failure, Jetons>> appel = contenuCoffre.startsWith(_prefixeAppareil)
        ? _depot.rouvrirSurAppareil(
            contenuCoffre.substring(_prefixeAppareil.length), await _stockage.identifiantAppareil())
        : _depot.rafraichir(contenuCoffre);
    return appel.timeout(_delaiReouverture, onTimeout: () => const Left(NetworkFailure()));
  }

  /// Reprise du code existant après une reconnexion : la saisie re-dérive la clé du coffre, dont l'ancien
  /// jeton est remplacé par le nouveau. Aucun appel réseau.
  Future<IssueDeverrouillage> reprendreCode(String code) async {
    final numero = await _numeroDuCode();
    switch (await _code.unlock(code)) {
      case UnlockFailure(:final remainingAttempts):
        return CodeFaux(remainingAttempts);
      case UnlockThrottled(:final remaining):
        return Patienter(remaining);
      case UnlockExhausted():
        await _codePerdu(numero);
        return const ReconnexionRequise();
      case UnlockSuccess():
        final contenu = await _contenuCoffre();
        if (contenu != null) await _code.updateRefreshToken(contenu);
        await _codeAccorde();
        await _stockage.marquerDeconnexionVolontaire(false);
        state = Connecte(Session.depuisJeton((await _stockage.jetonAcces())!));
        return const Deverrouille();
    }
  }

  static const _codeBloque =
      'Code incorrect à plusieurs reprises. Saisissez votre numéro : un administrateur validera votre nouveau code.';

  /// Numéro (10 chiffres) du compte auquel le code est rattaché, pour ne pas le redemander ; `null` si inconnu.
  Future<String?> _numeroDuCode() async =>
      RegExp(r'^225([0-9]{10})$').firstMatch(await _code.account() ?? '')?.group(1);

  /// « Code oublié ? » (ADR 0041) : envoie la demande de nouveau code à l'administrateur, sans redemander le numéro.
  /// Le code n'est effacé qu'une fois la demande partie. Renvoie un message d'erreur, ou `null`.
  Future<String?> oublierCode() async {
    // D'abord : une fermeture de l'application en cours de route ne doit pas faire sauter la validation. Sans effet si
    // l'utilisateur retrouve son code entre-temps.
    await _stockage.marquerCodeOublie(true);
    final numero = await _numeroDuCode();
    if (numero == null) {
      await _effacerCode();
      state = const NonConnecte('Saisissez votre numéro : un administrateur validera votre nouveau code.');
      return null;
    }
    try {
      await _demanderCode(numero);
      return null;
    } on AuthFailure catch (e) {
      // Numéro que le serveur ne reconnaît plus : à ressaisir.
      await _effacerCode();
      state = NonConnecte(e.message);
      return null;
    } catch (e) {
      return messageAuth(e);
    }
  }

  /// Trop de codes faux : `tmk_pin` a déjà effacé le code, la demande part d'elle-même.
  Future<void> _codePerdu(String? numero) async {
    await _stockage.marquerCodeOublie(true);
    if (numero == null) {
      await _effacerCode();
      state = const NonConnecte(_codeBloque);
      return;
    }
    try {
      await _demanderCode(numero, bloque: true);
    } on AuthFailure catch (e) {
      await _effacerCode();
      state = NonConnecte(e.message);
    } catch (e) {
      await _attendreCode(numero, null, message: messageAuth(e), bloque: true);
    }
  }

  /// Nouvelle demande après un refus, une expiration ou un envoi impossible. Renvoie un message d'erreur, ou `null`.
  Future<String?> renvoyerDemandeCode() async {
    final numero = (await _demandeCodeConservee())?.$1;
    if (numero == null) {
      state = const NonConnecte();
      return null;
    }
    try {
      await _demanderCode(numero);
      return null;
    } on AuthFailure catch (e) {
      await _stockage.enregistrerDemandeCode(null);
      state = NonConnecte(e.message);
      return null;
    } catch (e) {
      return messageAuth(e);
    }
  }

  /// Quitte l'attente pour saisir un autre numéro. L'accord d'un administrateur reste dû.
  Future<void> abandonnerDemandeCode() async {
    await _stockage.enregistrerDemandeCode(null);
    state = const NonConnecte();
  }

  Future<void> _demanderCode(String numero, {bool bloque = false}) async {
    final resultat = (await _depot.connecterParTelephone(
            numero, await _stockage.identifiantAppareil(), _libelleAppareil(), codeOublie: true))
        .getOrElse((f) => throw f);
    switch (resultat) {
      case ValidationAttendue(:final demande):
        await _attendreCode(numero, demande, bloque: bloque);
      case SessionOuverte(:final jetons):
        await _effacerCode();
        await _ouvrir(jetons);
    }
  }

  Future<void> _attendreCode(String numero, DemandeValidation? demande, {String? message, bool bloque = false}) async {
    // Avant d'effacer le code : relancée à cet instant, l'application reprend l'attente.
    await _stockage.enregistrerDemandeCode(jsonEncode({'numero': numero, 'demande': demande?.versJson()}));
    await _effacerCode();
    state = NouveauCodeDemande(demande: demande, message: message, bloque: bloque);
  }

  Future<(String, DemandeValidation?)?> _demandeCodeConservee() async {
    final contenu = await _stockage.demandeCode();
    if (contenu == null) return null;
    final j = jsonDecode(contenu) as Map<String, dynamic>;
    final demande = j['demande'] as Map<String, dynamic>?;
    return (j['numero'] as String, demande == null ? null : DemandeValidation.depuisJson(demande));
  }

  /// Efface le code et ferme la session.
  Future<void> _effacerCode() async {
    _session.arreter();
    final rafraichissement = await _stockage.jetonRafraichissement();
    final appareil = await _stockage.jetonAppareil();
    if (rafraichissement != null) unawaited(_depot.deconnecter(rafraichissement, jetonAppareil: appareil));
    await _code.reset();
    await _stockage.effacer();
    await _stockage.marquerDeconnexionVolontaire(true);
  }

  // ── Biométrie ─────────────────────────────────────────────────────────────

  Future<BiometricAvailability> disponibiliteBiometrie() => _biometrie.availability();

  Future<bool> biometrieActive() => _code.isBiometricsEnabled();

  /// À proposer une seule fois, sur un appareil compatible, session déverrouillée.
  Future<BiometricAvailability?> biometrieAProposer() async {
    if (!_avecCode || await _code.hasProposedBiometrics() || await _code.isBiometricsEnabled() || !_code.isUnlocked) {
      return null;
    }
    final dispo = await _biometrie.availability();
    return dispo.disponible ? dispo : null;
  }

  Future<void> biometrieProposee() => _code.markBiometricsProposed();

  /// Active l'option après validation par l'OS. Renvoie un message d'erreur, ou `null`.
  Future<String?> activerBiometrie() async {
    final dispo = await _biometrie.availability();
    if (!dispo.disponible) return dispo.raison ?? 'Le déverrouillage biométrique n\'est pas disponible.';
    final reponse = await _session.sortieAttendue(
        () => _biometrie.authenticate(raison: 'Confirmez votre identité pour activer ${dispo.libelleAvecArticle}.'));
    return switch (reponse) {
      BiometricDismissed() => 'Activation annulée.',
      BiometricUnavailable(:final message) => message,
      BiometricAccepted() => await _code.enableBiometrics()
          ? null
          : 'Session verrouillée. Saisissez votre code, puis réessayez.',
    };
  }

  Future<void> desactiverBiometrie() => _code.disableBiometrics();
}

/// Erreur d'action présentée par les pages (message du backend ou de la couche réseau).
String messageAuth(Object erreur) => erreur is Failure ? erreur.message : Failure.depuis(erreur).message;

