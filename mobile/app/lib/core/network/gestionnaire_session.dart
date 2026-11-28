import 'dart:async';

import 'package:flutter/widgets.dart';

/// Pourquoi la session doit repasser sous clé.
enum RaisonVerrouillage {
  /// Aucune interaction pendant [GestionnaireSession.inactiviteMax].
  inactivite,

  /// L'utilisateur a quitté l'application : elle se verrouille aussitôt et redemande le code au retour.
  arrierePlan,
}

/// Cycle de vie de la session sur mobile, comme le `SessionManager` de VTC Manager : rafraîchissement anticipé
/// du jeton d'accès, verrouillage après inactivité ou au passage en arrière-plan. Les sorties voulues
/// (appareil photo, invite biométrique) ne verrouillent pas.
class GestionnaireSession with WidgetsBindingObserver {
  GestionnaireSession({
    required this.rafraichir,
    this.inactiviteMax = const Duration(minutes: 15),
    this.absenceVoulueMax = const Duration(minutes: 10),
    DateTime Function()? horloge,
  }) : _maintenant = horloge ?? DateTime.now;

  /// Renouvelle les jetons (appelé avant l'expiration du jeton d'accès et au retour au premier plan).
  final Future<bool> Function() rafraichir;

  final Duration inactiviteMax;

  /// Une sortie voulue plus longue que ce délai verrouille quand même au retour.
  final Duration absenceVoulueMax;

  final DateTime Function() _maintenant;

  static const _delaiApresSortie = Duration(seconds: 3);

  final _verrouillages = StreamController<RaisonVerrouillage>.broadcast();
  Timer? _minuterieRafraichissement;
  Timer? _minuterieInactivite;
  bool _demarre = false;
  bool _observe = false;
  DateTime? _departLe;
  int _sortiesEnCours = 0;
  DateTime? _finDerniereSortie;
  bool _departVoulu = false;

  Stream<RaisonVerrouillage> get verrouillages => _verrouillages.stream;

  bool get demarre => _demarre;

  /// Session ouverte : rafraîchissement planifié selon l'expiration du jeton, compteur d'inactivité armé.
  void demarrer({DateTime? expirationAcces, bool surveillerCycleDeVie = true}) {
    _demarre = true;
    if (surveillerCycleDeVie && !_observe) {
      _observe = true;
      WidgetsBinding.instance.addObserver(this);
    }
    planifierRafraichissement(expirationAcces);
    if (surveillerCycleDeVie) _rearmerInactivite();
  }

  void arreter() {
    _demarre = false;
    _minuterieRafraichissement?.cancel();
    _minuterieInactivite?.cancel();
    _departLe = null;
    _departVoulu = false;
    if (_observe) {
      _observe = false;
      WidgetsBinding.instance.removeObserver(this);
    }
  }

  /// Rafraîchit quand 75 % de la durée du jeton est écoulée, au plus tard 30 s avant son expiration.
  void planifierRafraichissement(DateTime? expiration) {
    _minuterieRafraichissement?.cancel();
    if (!_demarre || expiration == null) return;
    final reste = expiration.difference(_maintenant());
    if (reste <= Duration.zero) {
      unawaited(rafraichir());
      return;
    }
    var delai = reste * 0.75;
    final auPlusTard = reste - const Duration(seconds: 30);
    if (auPlusTard < delai) delai = auPlusTard;
    if (delai < const Duration(seconds: 5)) delai = const Duration(seconds: 5);
    _minuterieRafraichissement = Timer(delai, () => unawaited(rafraichir()));
  }

  /// À chaque interaction (toucher, saisie) : réarme le compteur d'inactivité.
  void activite() {
    if (_demarre && _observe) _rearmerInactivite();
  }

  /// [action] fait quitter l'application pour revenir avec un résultat (photo, invite biométrique) : cette
  /// sortie-là ne verrouille pas.
  Future<T> sortieAttendue<T>(Future<T> Function() action) async {
    _sortiesEnCours++;
    try {
      return await action();
    } finally {
      _sortiesEnCours--;
      _finDerniereSortie = _maintenant();
    }
  }

  bool get _sortieVoulue {
    if (_sortiesEnCours > 0) return true;
    final fin = _finDerniereSortie;
    return fin != null && _maintenant().difference(fin) < _delaiApresSortie;
  }

  void _rearmerInactivite() {
    _minuterieInactivite?.cancel();
    _minuterieInactivite = Timer(inactiviteMax, () => _verrouiller(RaisonVerrouillage.inactivite));
  }

  void _verrouiller(RaisonVerrouillage raison) {
    arreter();
    if (!_verrouillages.isClosed) _verrouillages.add(raison);
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    switch (state) {
      case AppLifecycleState.resumed:
        _departVoulu = false;
        final depart = _departLe;
        _departLe = null;
        if (depart != null && _maintenant().difference(depart) > absenceVoulueMax) {
          _verrouiller(RaisonVerrouillage.arrierePlan);
          return;
        }
        unawaited(rafraichir());
        _rearmerInactivite();
      case AppLifecycleState.inactive:
        // Volet de notifications, invite système : rien à verrouiller, sauf début d'une sortie voulue.
        if (_demarre && _sortieVoulue) _departVoulu = true;
      case AppLifecycleState.hidden:
      case AppLifecycleState.paused:
        if (!_demarre || _departLe != null) return;
        _minuterieRafraichissement?.cancel();
        _minuterieInactivite?.cancel();
        final voulue = _sortieVoulue || _departVoulu;
        _departVoulu = false;
        if (voulue) {
          _departLe = _maintenant();
          return;
        }
        // L'aperçu du sélecteur d'applications et le retour montrent l'écran de code, jamais les données.
        _verrouiller(RaisonVerrouillage.arrierePlan);
      case AppLifecycleState.detached:
        _minuterieRafraichissement?.cancel();
        _minuterieInactivite?.cancel();
    }
  }
}
