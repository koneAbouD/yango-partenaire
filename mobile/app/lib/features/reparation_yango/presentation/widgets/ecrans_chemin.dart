part of 'ecrans_reglages.dart';

// Du menu du téléphone à la fiche de Yango Pro : le chemin que le chauffeur suit à la main.

typedef _Appli = (IconData, String, Color);

const List<_Appli> _applisMenu = [
  (Icons.photo_camera_rounded, 'Appareil photo', Color(0xFFE5484D)),
  (Icons.calendar_month_rounded, 'Agenda', Color(0xFF2F80ED)),
  (Icons.calculate_rounded, 'Calculatrice', Color(0xFF2E9E5B)),
  (Icons.contacts_rounded, 'Contacts', Color(0xFFF2811D)),
  (Icons.photo_rounded, 'Galerie', Color(0xFFD6418F)),
  (Icons.schedule_rounded, 'Horloge', Color(0xFF5B5BD6)),
  (Icons.sms_rounded, 'Messages', Color(0xFF2F80ED)),
  (Icons.folder_rounded, 'Mes fichiers', Color(0xFFF0A81C)),
  (Icons.sticky_note_2_rounded, 'Notes', Color(0xFFE5703A)),
  (Icons.settings_rounded, 'Paramètres', Color(0xFF6B7280)),
  (Icons.call_rounded, 'Téléphone', Color(0xFF2E9E5B)),
];

/// Écran d'accueil (glisser vers le haut) puis menu des applications.
class _Lanceur extends StatelessWidget {
  const _Lanceur({required this.modele, required this.ouvert});

  final ModeleReglages modele;
  final bool ouvert;

  bool get _samsung => modele == ModeleReglages.samsung;

  Widget _appli(_Appli appli) => SizedBox(
        width: 80,
        child: Column(children: [
          Container(
            width: 54,
            height: 54,
            decoration:
                BoxDecoration(color: appli.$3, borderRadius: BorderRadius.circular(_samsung ? 18 : 27)),
            child: Icon(appli.$1, size: 29, color: Colors.white),
          ),
          const SizedBox(height: 6),
          Text(appli.$2,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                  fontSize: 12, fontWeight: FontWeight.w500, color: ouvert ? _encre : Colors.white)),
        ]),
      );

  @override
  Widget build(BuildContext context) => ouvert ? _menu(context) : _accueil();

  Widget _accueil() {
    final bas = [_applisMenu[10], _applisMenu[6], _applisMenu[0], _applisMenu[4]];
    return DecoratedBox(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xFF86A8E7), Color(0xFF3E5CB8), Color(0xFF1B2350)],
        ),
      ),
      child: Column(children: [
        const BarreEtat(couleur: Colors.white),
        const SizedBox(height: 44),
        const Text('09:41', style: TextStyle(fontSize: 54, fontWeight: FontWeight.w300, color: Colors.white, height: 1)),
        const SizedBox(height: 6),
        const Text('Vendredi 25 décembre', style: TextStyle(fontSize: 15, color: Colors.white)),
        const Expanded(
          child: Center(
            child: Cible(
              glisser: 130,
              doigt: Alignment(0, 0.72),
              child: _FlecheHaut(),
            ),
          ),
        ),
        Row(mainAxisAlignment: MainAxisAlignment.spaceEvenly, children: [for (final a in bas) _appli(a)]),
        const SizedBox(height: 16),
        const BarreGestes(couleur: Colors.white),
      ]),
    );
  }

  Widget _menu(BuildContext context) {
    Widget rangee(List<Widget> applis) => Padding(
          padding: const EdgeInsets.only(bottom: 22),
          child: Row(mainAxisAlignment: MainAxisAlignment.spaceEvenly, children: applis),
        );
    final tuiles = [
      for (final a in _applisMenu)
        if (a.$2 == 'Paramètres')
          Cible(rayon: 20, marge: 6, doigt: const Alignment(0.35, 1.02), child: _appli(a))
        else
          _appli(a),
      SizedBox(
        width: 80,
        child: Column(children: [
          IconeYango.dessiner(context, 54, rayon: _samsung ? 0.33 : 0.5),
          const SizedBox(height: 6),
          const Text('Yango Pro', maxLines: 1, style: TextStyle(fontSize: 12, fontWeight: FontWeight.w500)),
        ]),
      ),
    ];
    return ColoredBox(
      color: _samsung ? const Color(0xFFE9ECF5) : _fondAndroid,
      child: Column(children: [
        const BarreEtat(),
        const Padding(padding: EdgeInsets.fromLTRB(20, 12, 20, 30), child: _Recherche('Rechercher')),
        for (var i = 0; i < tuiles.length; i += 4) rangee(tuiles.sublist(i, i + 4)),
        const Spacer(),
        const BarreGestes(),
      ]),
    );
  }
}

/// Traînée du geste : vers le haut.
class _FlecheHaut extends StatelessWidget {
  const _FlecheHaut();

  @override
  Widget build(BuildContext context) => Container(
        width: 62,
        height: 210,
        alignment: Alignment.topCenter,
        padding: const EdgeInsets.only(top: 6),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(31),
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [Cible.couleur, Cible.couleur.withValues(alpha: 0)],
          ),
        ),
        child: const Column(children: [
          Icon(Icons.keyboard_arrow_up_rounded, size: 48, color: Colors.white),
          Icon(Icons.keyboard_arrow_up_rounded, size: 40, color: Color(0x99FFFFFF)),
        ]),
      );
}

class _Recherche extends StatelessWidget {
  const _Recherche(this.texte);

  final String texte;

  @override
  Widget build(BuildContext context) => Container(
        height: 48,
        padding: const EdgeInsets.symmetric(horizontal: 18),
        decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(24)),
        child: Row(children: [
          const Icon(Icons.search_rounded, size: 22, color: _gris),
          const SizedBox(width: 12),
          Expanded(
            child: Text(texte,
                maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 15.5, color: _gris)),
          ),
        ]),
      );
}

/// Ligne à pastille d'icône : rubriques de Paramètres et listes d'applications.
class _LigneIcone extends StatelessWidget {
  const _LigneIcone(this.titre, this.resume, {required this.pastille, this.vertical = 9});

  final String titre;
  final String? resume;
  final Widget pastille;
  final double vertical;

  @override
  Widget build(BuildContext context) => Padding(
        padding: EdgeInsets.symmetric(horizontal: 16, vertical: vertical),
        child: Row(children: [
          pastille,
          const SizedBox(width: 14),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(titre,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontSize: 15.5, fontWeight: FontWeight.w500)),
              if (resume != null)
                Text(resume!,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(fontSize: 12.5, color: _gris)),
            ]),
          ),
        ]),
      );
}

Widget _pastille(IconData icone, Color fond, Color encre, {double taille = 36, double rayon = 0.5}) => Container(
      width: taille,
      height: taille,
      decoration: BoxDecoration(color: fond, borderRadius: BorderRadius.circular(taille * rayon)),
      child: Icon(icone, size: taille * 0.56, color: encre),
    );

/// Lignes Android : cartes jointives, coins ronds aux extrémités.
class _BlocAndroid extends StatelessWidget {
  const _BlocAndroid({required this.lignes, this.cible});

  final List<Widget> lignes;

  /// Rang de la ligne à toucher.
  final int? cible;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(14, 0, 14, 12),
        child: Column(children: [
          for (var i = 0; i < lignes.length; i++)
            Padding(
              padding: const EdgeInsets.only(bottom: 2),
              child: _entourer(
                i == cible,
                DecoratedBox(
                  decoration: BoxDecoration(
                    color: _carteAndroid,
                    borderRadius: BorderRadius.vertical(
                      top: Radius.circular(i == 0 ? 20 : 4),
                      bottom: Radius.circular(i == lignes.length - 1 ? 20 : 4),
                    ),
                  ),
                  child: lignes[i],
                ),
              ),
            ),
        ]),
      );
}

Widget _entourer(bool cible, Widget ligne, {double marge = 2}) => cible
    ? Cible(rayon: 16, marge: marge, doigt: const Alignment(0.72, 0.4), child: ligne)
    : ligne;

/// Écran long, coupé en bas comme une liste que l'on fait défiler.
class _ListeCoupee extends StatelessWidget {
  const _ListeCoupee({required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Expanded(
        child: SingleChildScrollView(
          physics: const NeverScrollableScrollPhysics(),
          child: Column(children: children),
        ),
      );
}

class _ParametresAndroid extends StatelessWidget {
  const _ParametresAndroid();

  @override
  Widget build(BuildContext context) {
    const bleu = Color(0xFFBDEBFF), encreBleu = Color(0xFF004E63);
    const rose = Color(0xFFFFD7EF), encreRose = Color(0xFF8A0056);
    const peche = Color(0xFFFFDCC3), encrePeche = Color(0xFF6B3500);
    return ColoredBox(
      color: _fondAndroid,
      child: Column(children: [
        const BarreEtat(),
        const Padding(
            padding: EdgeInsets.fromLTRB(14, 10, 14, 14), child: _Recherche('Rechercher dans les paramètres')),
        _ListeCoupee(children: [
          _BlocAndroid(lignes: [
            _LigneIcone('Réseau et Internet', 'Mobile, Wi-Fi, point d\'accès',
                pastille: _pastille(Icons.wifi_rounded, bleu, encreBleu)),
            _LigneIcone('Appareils connectés', 'Bluetooth, association',
                pastille: _pastille(Icons.devices_rounded, bleu, encreBleu)),
          ]),
          _BlocAndroid(cible: 0, lignes: [
            _LigneIcone('Applications', 'Applications récentes, applications par défaut',
                pastille: _pastille(Icons.apps_rounded, const Color(0xFFD3E3FF), const Color(0xFF12448F))),
            _LigneIcone('Notifications', 'Historique des notifications',
                pastille: _pastille(Icons.notifications_rounded, rose, encreRose)),
            _LigneIcone('Son et vibreur', 'Volume et technologies haptiques',
                pastille: _pastille(Icons.volume_up_rounded, rose, encreRose)),
            _LigneIcone('Modes', 'Ne pas déranger',
                pastille: _pastille(Icons.do_not_disturb_on_rounded, rose, encreRose)),
            _LigneIcone('Écran et commandes tactiles', 'Thème sombre, taille de police',
                pastille: _pastille(Icons.brightness_6_rounded, peche, encrePeche)),
            _LigneIcone('Fond d\'écran et style', 'Couleurs, icônes à thème',
                pastille: _pastille(Icons.palette_rounded, peche, encrePeche)),
          ]),
        ]),
      ]),
    );
  }
}

class _ApplicationsAndroid extends StatelessWidget {
  const _ApplicationsAndroid();

  @override
  Widget build(BuildContext context) => const ColoredBox(
        color: _fondAndroid,
        child: Column(children: [
          BarreEtat(),
          _EnTeteAndroid('Applications'),
          _BlocAndroid(cible: 0, lignes: [
            _LigneTexte('Toutes les applis', '84 applications installées'),
            _LigneTexte('Applis par défaut', 'Navigateur, téléphone et messages'),
            _LigneTexte('Temps d\'utilisation', null),
            _LigneTexte('Applis inutilisées', '3 applis inutilisées'),
            _LigneTexte('Utilisation de la batterie par les applis', 'Définir l\'utilisation de la batterie'),
            _LigneTexte('Accès spéciaux des applis', null),
          ]),
          Spacer(),
          BarreGestes(),
        ]),
      );
}

class _LigneTexte extends StatelessWidget {
  const _LigneTexte(this.titre, this.resume);

  final String titre;
  final String? resume;

  @override
  Widget build(BuildContext context) => Container(
        width: double.infinity,
        constraints: const BoxConstraints(minHeight: 60),
        alignment: Alignment.centerLeft,
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 9),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(titre,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(fontSize: 15.5, fontWeight: FontWeight.w500)),
          if (resume != null)
            Text(resume!,
                maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 12.5, color: _gris)),
        ]),
      );
}

/// Applications voisines de Yango Pro dans l'ordre alphabétique.
List<Widget> _listeApplis(BuildContext context, {required double rayon}) {
  Widget icone(IconData i, Color c) => _pastille(i, c, Colors.white, taille: 40, rayon: rayon);
  return [
    _LigneIcone('Notes', '38 Mo', pastille: icone(Icons.sticky_note_2_rounded, const Color(0xFFE5703A))),
    _LigneIcone('Paramètres', '61 Mo', pastille: icone(Icons.settings_rounded, const Color(0xFF6B7280))),
    _LigneIcone('Téléphone', '92 Mo', pastille: icone(Icons.call_rounded, const Color(0xFF2E9E5B))),
    _LigneIcone('Vidéos', '47 Mo', pastille: icone(Icons.play_circle_rounded, const Color(0xFF5B5BD6))),
    _LigneIcone('Yango Pro', '1,11 Go', pastille: IconeYango.dessiner(context, 40, rayon: rayon)),
  ];
}

class _ListeApplisAndroid extends StatelessWidget {
  const _ListeApplisAndroid();

  @override
  Widget build(BuildContext context) => ColoredBox(
        color: _fondAndroid,
        child: Column(children: [
          const BarreEtat(),
          const _EnTeteAndroid('Toutes les applis'),
          const SizedBox(height: 6),
          _BlocAndroid(
            cible: 5,
            lignes: [
              _LigneIcone('Messages', '74 Mo',
                  pastille: _pastille(Icons.sms_rounded, const Color(0xFF2F80ED), Colors.white, taille: 40)),
              ..._listeApplis(context, rayon: 0.5),
            ],
          ),
          const Spacer(),
          const BarreGestes(),
        ]),
      );
}

class _ParametresSamsung extends StatelessWidget {
  const _ParametresSamsung();

  @override
  Widget build(BuildContext context) {
    Widget ligne(String titre, String resume, IconData icone, Color couleur) => _LigneIcone(titre, resume,
        vertical: 8, pastille: _pastille(icone, couleur, Colors.white, taille: 32, rayon: 0.4));
    return ColoredBox(
      color: _fondSamsung,
      child: Column(children: [
        const BarreEtat(),
        const Padding(
          padding: EdgeInsets.fromLTRB(24, 10, 24, 12),
          child: Row(children: [
            Expanded(child: Text('Paramètres', style: TextStyle(fontSize: 21, fontWeight: FontWeight.w600))),
            Icon(Icons.search_rounded, size: 24),
          ]),
        ),
        _ListeCoupee(children: [
          _CarteSamsung(children: [
            ligne('Affichage', 'Luminosité, mode Sombre', Icons.wb_sunny_rounded, const Color(0xFF55A630)),
            ligne('Batterie', 'Économie d\'énergie, charge', Icons.battery_full_rounded, const Color(0xFF2A9D8F)),
          ]),
          const SizedBox(height: 10),
          _CarteSamsung(children: [
            ligne('Fond d\'écran et style', 'Fonds d\'écran, couleurs', Icons.palette_rounded, const Color(0xFFD6418F)),
            ligne('Écran d\'accueil', 'Mise en page, badges', Icons.home_rounded, const Color(0xFF3E7BE0)),
          ]),
          const SizedBox(height: 10),
          _CarteSamsung(children: [
            ligne('Sécurité et confidentialité', 'Biométrie, autorisations', Icons.shield_rounded,
                const Color(0xFF4C6EF5)),
            ligne('Localisation', 'Demandes de localisation', Icons.location_on_rounded, const Color(0xFF2E9E5B)),
          ]),
          const SizedBox(height: 10),
          _CarteSamsung(children: [
            _entourer(
                true, ligne('Applications', 'Par défaut, paramètres', Icons.apps_rounded, const Color(0xFF3E7BE0)),
                marge: -1),
            ligne('Gestion globale', 'Langue, date et heure', Icons.tune_rounded, const Color(0xFF6B7280)),
          ]),
        ]),
      ]),
    );
  }
}

class _ApplicationsSamsung extends StatelessWidget {
  const _ApplicationsSamsung();

  @override
  Widget build(BuildContext context) {
    final applis = _listeApplis(context, rayon: 0.33);
    return ColoredBox(
      color: _fondSamsung,
      child: Column(children: [
        const BarreEtat(),
        const _EnTeteSamsung('Applications'),
        _ListeCoupee(children: [
          const _CarteSamsung(children: [_LigneSamsung('Paramètres applications Samsung')]),
          const _SectionSamsung('Vos applications'),
          _CarteSamsung(children: [
            for (var i = 0; i < applis.length; i++) _entourer(i == applis.length - 1, applis[i], marge: -2),
          ]),
        ]),
        const BarreGestes(),
      ]),
    );
  }
}
