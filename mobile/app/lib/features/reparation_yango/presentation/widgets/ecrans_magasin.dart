import 'package:flutter/material.dart';

import 'telephone.dart';

enum CiblePlay { mettreAJour, desinstaller, installer }

const _vertPlay = Color(0xFF01875F);
const _grisTexte = Color(0xFF5F6368);

/// Fiche de Yango Pro dans Google Play.
class EcranPlay extends StatelessWidget {
  const EcranPlay(this.cible, {super.key});

  final CiblePlay cible;

  @override
  Widget build(BuildContext context) => ColoredBox(
        color: Colors.white,
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          const BarreEtat(),
          const Padding(
            padding: EdgeInsets.fromLTRB(20, 10, 20, 16),
            child: Row(children: [
              Icon(Icons.arrow_back_rounded, size: 23, color: _grisTexte),
              Spacer(),
              Icon(Icons.search_rounded, size: 23, color: _grisTexte),
              SizedBox(width: 20),
              Icon(Icons.more_vert_rounded, size: 23, color: _grisTexte),
            ]),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 22),
            child: Row(children: [
              IconeYango.dessiner(context, 70, rayon: 0.22),
              const SizedBox(width: 18),
              const Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text('Yango Pro', style: TextStyle(fontSize: 23, fontWeight: FontWeight.w500)),
                  SizedBox(height: 4),
                  Text('Application chauffeur',
                      style: TextStyle(fontSize: 14, fontWeight: FontWeight.w500, color: _vertPlay)),
                ]),
              ),
            ]),
          ),
          const SizedBox(height: 26),
          Padding(padding: const EdgeInsets.symmetric(horizontal: 22), child: _boutons()),
          const SizedBox(height: 28),
          const _Paragraphe('À propos de l\'application', [1, 0.92, 0.6]),
          const SizedBox(height: 26),
          SizedBox(
            height: 168,
            child: ListView(
              scrollDirection: Axis.horizontal,
              physics: const NeverScrollableScrollPhysics(),
              padding: const EdgeInsets.symmetric(horizontal: 22),
              children: const [_Vignette(Icons.map_outlined), _Vignette(Icons.route_rounded), _Vignette(Icons.payments_outlined), _Vignette(Icons.star_outline_rounded)],
            ),
          ),
          const Spacer(),
          const Center(child: BarreGestes()),
        ]),
      );

  Widget _boutons() {
    const cadre = Color(0xFFBDC1C6);
    Widget bouton(String texte, {required bool plein}) => Container(
          height: 42,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: plein ? _vertPlay : Colors.white,
            borderRadius: BorderRadius.circular(21),
            border: plein ? null : Border.all(color: cadre),
          ),
          child: Text(texte,
              style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w600, color: plein ? Colors.white : _vertPlay)),
        );
    if (cible == CiblePlay.installer) {
      return Cible(rayon: 28, doigt: const Alignment(0.62, 0.7), child: bouton('Installer', plein: true));
    }
    final gauche = bouton('Désinstaller', plein: false);
    final maj = cible == CiblePlay.mettreAJour;
    final droite = bouton(maj ? 'Mettre à jour' : 'Ouvrir', plein: true);
    const doigt = Alignment(0.62, 0.7);
    return Row(children: [
      Expanded(child: maj ? gauche : Cible(rayon: 28, doigt: doigt, child: gauche)),
      const SizedBox(width: 14),
      Expanded(child: maj ? Cible(rayon: 28, doigt: doigt, child: droite) : droite),
    ]);
  }
}

class _Vignette extends StatelessWidget {
  const _Vignette(this.icone);

  final IconData icone;

  @override
  Widget build(BuildContext context) => Container(
        width: 94,
        margin: const EdgeInsets.only(right: 10),
        decoration: BoxDecoration(color: const Color(0xFFF1F3F4), borderRadius: BorderRadius.circular(12)),
        child: Icon(icone, size: 32, color: const Color(0xFFBDC1C6)),
      );
}

/// Titre et lignes de texte figurées : on ne prête pas à la fiche un contenu qu'elle n'a pas.
class _Paragraphe extends StatelessWidget {
  const _Paragraphe(this.titre, this.lignes);

  final String titre;
  final List<double> lignes;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(horizontal: 22),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(titre, style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w500)),
          const SizedBox(height: 14),
          for (final part in lignes)
            FractionallySizedBox(
              widthFactor: part,
              child: Container(
                height: 9,
                margin: const EdgeInsets.only(bottom: 9),
                decoration: BoxDecoration(color: const Color(0xFFE8EAED), borderRadius: BorderRadius.circular(5)),
              ),
            ),
        ]),
      );
}

enum CibleIphone { menu, confirmer, appStore }

const _rouge = Color(0xFFFF3B30);
const _bleu = Color(0xFF007AFF);

/// Suppression puis réinstallation sur iPhone.
class EcranIphone extends StatelessWidget {
  const EcranIphone(this.cible, {super.key});

  final CibleIphone cible;

  @override
  Widget build(BuildContext context) => switch (cible) {
        CibleIphone.appStore => _appStore(context),
        CibleIphone.menu => _accueil(context, menu: true),
        CibleIphone.confirmer => Stack(fit: StackFit.expand, children: [
            _accueil(context, menu: false),
            const ColoredBox(color: Color(0x59000000)),
            Center(child: _alerte()),
          ]),
      };

  Widget _accueil(BuildContext context, {required bool menu}) {
    const apps = [
      (Icons.phone_rounded, Color(0xFF34C759)), (Icons.mail_rounded, Color(0xFF1E90FF)),
      (Icons.photo_camera_rounded, Color(0xFF8E8E93)), (Icons.map_rounded, Color(0xFF30B0C7)),
      (Icons.calendar_month_rounded, Color(0xFFFF9500)), (Icons.music_note_rounded, Color(0xFFFF2D55)),
      (Icons.wb_sunny_rounded, Color(0xFF5AC8FA)),
    ];
    Widget ombre(Widget enfant) => menu ? Opacity(opacity: 0.35, child: enfant) : enfant;
    return DecoratedBox(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft, end: Alignment.bottomRight,
          colors: [Color(0xFF274B8F), Color(0xFF6A5FB5), Color(0xFFE59A7B)],
        ),
      ),
      child: Stack(children: [
        const Positioned(left: 0, right: 0, top: 0, child: BarreEtat(couleur: Colors.white, iphone: true)),
        for (var i = 0; i < apps.length; i++)
          Positioned(
            left: 27.0 + (i % 4) * 82,
            top: 66.0 + (i ~/ 4) * 92,
            child: ombre(Container(
              width: 60,
              height: 60,
              decoration: BoxDecoration(color: apps[i].$2, borderRadius: BorderRadius.circular(14)),
              child: Icon(apps[i].$1, size: 33, color: Colors.white),
            )),
          ),
        Positioned(
          left: 27.0 + 3 * 82 - 6,
          top: 158,
          child: Column(children: [
            IconeYango.dessiner(context, 60, rayon: 0.23),
            const SizedBox(height: 5),
            const SizedBox(
              width: 72,
              child: Text('Yango Pro',
                  textAlign: TextAlign.center, style: TextStyle(fontSize: 12, color: Colors.white)),
            ),
          ]),
        ),
        if (menu)
          Positioned(
            right: 24,
            top: 250,
            width: 254,
            child: Container(
              decoration: BoxDecoration(color: const Color(0xF2F6F6F8), borderRadius: BorderRadius.circular(16)),
              child: const Column(children: [
                Cible(
                  rayon: 16,
                  marge: 0,
                  doigt: Alignment(0.25, 0.5),
                  child: _LigneMenu('Supprimer l\'app', Icons.remove_circle_outline_rounded, _rouge),
                ),
                Divider(height: 1, color: Color(0xFFD5D5DA)),
                _LigneMenu('Partager l\'app', Icons.ios_share_rounded, Colors.black),
                Divider(height: 1, color: Color(0xFFD5D5DA)),
                _LigneMenu('Modifier l\'écran d\'accueil', Icons.apps_rounded, Colors.black),
              ]),
            ),
          ),
        const Positioned(left: 0, right: 0, bottom: 2, child: Center(child: BarreGestes(couleur: Colors.white))),
      ]),
    );
  }

  Widget _alerte() {
    Widget choix(String texte, Color couleur, {bool gras = false}) => Container(
          width: double.infinity,
          padding: const EdgeInsets.symmetric(vertical: 13),
          alignment: Alignment.center,
          child: Text(texte,
              style: TextStyle(fontSize: 16.5, color: couleur, fontWeight: gras ? FontWeight.w600 : FontWeight.w400)),
        );
    const filet = Divider(height: 1, color: Color(0xFFD5D5DA));
    return Container(
      width: 278,
      decoration: BoxDecoration(color: const Color(0xFFF6F6F8), borderRadius: BorderRadius.circular(18)),
      child: Column(mainAxisSize: MainAxisSize.min, children: [
        const Padding(
          padding: EdgeInsets.fromLTRB(20, 20, 20, 18),
          child: Column(children: [
            Text('Supprimer « Yango Pro » ?',
                textAlign: TextAlign.center, style: TextStyle(fontSize: 17, fontWeight: FontWeight.w600)),
            SizedBox(height: 5),
            Text('La suppression de cette app supprimera aussi ses données.',
                textAlign: TextAlign.center, style: TextStyle(fontSize: 13.5)),
          ]),
        ),
        filet,
        Cible(rayon: 14, marge: -2, doigt: const Alignment(0.5, 0.4), child: choix('Supprimer', _rouge, gras: true)),
        filet,
        choix('Annuler', _bleu),
      ]),
    );
  }

  Widget _appStore(BuildContext context) => ColoredBox(
        color: Colors.white,
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          const BarreEtat(iphone: true),
          const Padding(
            padding: EdgeInsets.fromLTRB(16, 10, 16, 20),
            child: Row(children: [
              Icon(Icons.arrow_back_ios_new_rounded, size: 19, color: _bleu),
              SizedBox(width: 5),
              Text('Rechercher', style: TextStyle(fontSize: 16.5, color: _bleu)),
            ]),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 20),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              IconeYango.dessiner(context, 104, rayon: 0.23),
              const SizedBox(width: 16),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  const Text('Yango Pro', style: TextStyle(fontSize: 21, fontWeight: FontWeight.w600)),
                  const Text('Application chauffeur', style: TextStyle(fontSize: 14, color: _grisTexte)),
                  const SizedBox(height: 20),
                  Cible(
                    rayon: 26,
                    doigt: const Alignment(0.6, 0.8),
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 6),
                      decoration: BoxDecoration(color: const Color(0xFFEFEFF4), borderRadius: BorderRadius.circular(20)),
                      child: const Icon(Icons.cloud_download_outlined, size: 24, color: _bleu),
                    ),
                  ),
                ]),
              ),
            ]),
          ),
          const SizedBox(height: 40),
          const _Paragraphe('Aperçu', [1, 0.8]),
          const SizedBox(height: 22),
          SizedBox(
            height: 200,
            child: ListView(
              scrollDirection: Axis.horizontal,
              physics: const NeverScrollableScrollPhysics(),
              padding: const EdgeInsets.symmetric(horizontal: 20),
              children: const [_Vignette(Icons.map_outlined), _Vignette(Icons.route_rounded), _Vignette(Icons.payments_outlined), _Vignette(Icons.star_outline_rounded)],
            ),
          ),
          const Spacer(),
          const Center(child: BarreGestes()),
        ]),
      );
}

class _LigneMenu extends StatelessWidget {
  const _LigneMenu(this.texte, this.icone, this.couleur);

  final String texte;
  final IconData icone;
  final Color couleur;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
        child: Row(children: [
          Expanded(child: Text(texte, style: TextStyle(fontSize: 16, color: couleur))),
          Icon(icone, size: 21, color: couleur),
        ]),
      );
}
