import 'package:flutter/material.dart';

import '../../domain/entities/etat_yango_pro.dart';
import 'telephone.dart';

part 'ecrans_chemin.dart';

/// Quel élément entourer.
enum CibleReglages {
  menu,
  parametres,
  applications,

  /// Android d'origine seulement : Samsung affiche la liste directement.
  toutesApplis,
  yangoPro,
  stockage,
  viderCache,
  cacheVide,
  effacerDonnees,
  confirmer,
}

/// Écrans des réglages, relevés sur Android 16 et sur One UI 9 (libellés français des deux systèmes, ADR 0038).
class EcranReglages extends StatelessWidget {
  const EcranReglages({super.key, required this.modele, required this.cible});

  final ModeleReglages modele;
  final CibleReglages cible;

  @override
  Widget build(BuildContext context) => switch ((modele, cible)) {
        (_, CibleReglages.menu) => _Lanceur(modele: modele, ouvert: false),
        (_, CibleReglages.parametres) => _Lanceur(modele: modele, ouvert: true),
        (ModeleReglages.android, CibleReglages.applications) => const _ParametresAndroid(),
        (ModeleReglages.android, CibleReglages.toutesApplis) => const _ApplicationsAndroid(),
        (ModeleReglages.android, CibleReglages.yangoPro) => const _ListeApplisAndroid(),
        (ModeleReglages.samsung, CibleReglages.applications) => const _ParametresSamsung(),
        (ModeleReglages.samsung, CibleReglages.toutesApplis || CibleReglages.yangoPro) => const _ApplicationsSamsung(),
        (ModeleReglages.android, CibleReglages.stockage) => const _InfosAndroid(),
        (ModeleReglages.android, _) => _StockageAndroid(cible),
        (ModeleReglages.samsung, CibleReglages.stockage) => const _InfosSamsung(),
        (ModeleReglages.samsung, _) => _StockageSamsung(cible),
      };
}

const _tailleAppli = '214 Mo';
const _tailleDonnees = '386 Mo';
const _tailleCache = '512 Mo';

String _cache(CibleReglages cible) => cible == CibleReglages.cacheVide ? '0 o' : _tailleCache;
String _total(CibleReglages cible) => cible == CibleReglages.cacheVide ? '600 Mo' : '1,11 Go';

// ── Android d'origine (Tecno, Infinix, Itel, Pixel… en restent proches) ──────────────────────────────────────────

const _fondAndroid = Color(0xFFECEDF6);
const _carteAndroid = Color(0xFFFBF8FF);
const _boutonAndroid = Color(0xFFB8CBFF);
const _accentAndroid = Color(0xFF475D92);
const _encre = Color(0xFF1B1B21);
const _gris = Color(0xFF5B5B64);

class _EnTeteAndroid extends StatelessWidget {
  const _EnTeteAndroid(this.titre);

  final String titre;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(20, 8, 20, 10),
        child: Row(children: [
          Container(
            width: 38,
            height: 38,
            decoration: const BoxDecoration(color: Color(0xFFE0E1EC), shape: BoxShape.circle),
            child: const Icon(Icons.arrow_back_rounded, size: 21, color: _gris),
          ),
          const SizedBox(width: 18),
          Expanded(
            child: Text(titre,
                maxLines: 1, overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontSize: 21, fontWeight: FontWeight.w500)),
          ),
        ]),
      );
}

class _ActionAndroid extends StatelessWidget {
  const _ActionAndroid(this.icone, this.texte, {this.actif = true});

  final IconData icone;
  final String texte;
  final bool actif;

  @override
  Widget build(BuildContext context) => Column(mainAxisSize: MainAxisSize.min, children: [
        Container(
          width: 70,
          height: 50,
          decoration: BoxDecoration(
              color: actif ? _boutonAndroid : _carteAndroid, borderRadius: BorderRadius.circular(25)),
          child: Icon(icone, size: 22, color: actif ? const Color(0xFF2F4578) : const Color(0xFFADADB5)),
        ),
        const SizedBox(height: 7),
        Text(texte, textAlign: TextAlign.center, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w500)),
      ]);
}

class _LigneAndroid extends StatelessWidget {
  const _LigneAndroid(this.titre, this.valeur, {this.premiere = false, this.derniere = false});

  final String titre;
  final String valeur;
  final bool premiere;
  final bool derniere;

  @override
  Widget build(BuildContext context) => Container(
        width: double.infinity,
        margin: const EdgeInsets.only(bottom: 2),
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 11),
        decoration: BoxDecoration(
          color: _carteAndroid,
          borderRadius: BorderRadius.vertical(
            top: Radius.circular(premiere ? 20 : 4),
            bottom: Radius.circular(derniere ? 20 : 4),
          ),
        ),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(titre,
              maxLines: 1, overflow: TextOverflow.ellipsis,
              style: const TextStyle(fontSize: 15.5, fontWeight: FontWeight.w500)),
          const SizedBox(height: 1),
          Text(valeur, maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 13, color: _gris)),
        ]),
      );
}

class _InfosAndroid extends StatelessWidget {
  const _InfosAndroid();

  @override
  Widget build(BuildContext context) => ColoredBox(
        color: _fondAndroid,
        child: Column(children: [
          const BarreEtat(),
          const _EnTeteAndroid('Infos sur l\'appli'),
          IconeYango.dessiner(context, 62),
          const SizedBox(height: 9),
          const Text('Yango Pro', style: TextStyle(fontSize: 20, fontWeight: FontWeight.w500)),
          const SizedBox(height: 16),
          const _Ajuste(ecart: 24, enfants: [
            _ActionAndroid(Icons.open_in_new_rounded, 'Ouvrir'),
            _ActionAndroid(Icons.delete_outline_rounded, 'Désinstaller'),
            _ActionAndroid(Icons.report_gmailerrorred_rounded, 'Forcer l\'arrêt'),
          ]),
          const SizedBox(height: 18),
          const Expanded(
            child: Padding(
              padding: EdgeInsets.symmetric(horizontal: 14),
              child: SingleChildScrollView(
                physics: NeverScrollableScrollPhysics(),
                clipBehavior: Clip.none,
                child: Column(children: [
                  _LigneAndroid('Notifications', 'Activé', premiere: true),
                  _LigneAndroid('Autorisations', 'Position, notifications'),
                  Cible(
                    rayon: 14,
                    marge: 2,
                    doigt: Alignment(0.72, 0.5),
                    child: _LigneAndroid('Espace de stockage et cache', '1,11 Go utilisé(s) dans : stockage interne'),
                  ),
                  _LigneAndroid('Consommation des données mobiles', '1,8 Go utilisé(s)'),
                  _LigneAndroid('Temps d\'écran', '4 h aujourd\'hui', derniere: true),
                ]),
              ),
            ),
          ),
        ]),
      );
}

class _StockageAndroid extends StatelessWidget {
  const _StockageAndroid(this.cible);

  final CibleReglages cible;

  @override
  Widget build(BuildContext context) {
    final vide = cible == CibleReglages.cacheVide;
    const effacer = _ActionAndroid(Icons.delete_outline_rounded, 'Vider l\'espace\nde stockage');
    final cache = _ActionAndroid(Icons.delete_outline_rounded, 'Vider\nle cache', actif: !vide);
    final page = ColoredBox(
      color: _fondAndroid,
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const BarreEtat(),
        const _EnTeteAndroid('Stockage'),
        Center(child: IconeYango.dessiner(context, 46)),
        const SizedBox(height: 8),
        const Center(child: Text('Yango Pro', style: TextStyle(fontSize: 18))),
        const SizedBox(height: 18),
        _Ajuste(ecart: 56, enfants: [
          cible == CibleReglages.effacerDonnees
              ? const Cible(marge: 9, doigt: Alignment(0.55, 1.05), child: effacer)
              : effacer,
          cible == CibleReglages.viderCache
              ? Cible(marge: 9, doigt: const Alignment(0.55, 1.05), child: cache)
              : cache,
        ]),
        const Padding(
          padding: EdgeInsets.fromLTRB(22, 22, 22, 8),
          child: Text('Espace utilisé',
              style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w500, color: _accentAndroid)),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14),
          child: Column(children: [
            const _LigneAndroid('Taille de l\'application', _tailleAppli, premiere: true),
            const _LigneAndroid('Données utilisateur', _tailleDonnees),
            _Resultat(actif: vide, child: _LigneAndroid('Cache', _cache(cible))),
            _LigneAndroid('Total', _total(cible), derniere: true),
          ]),
        ),
        const Spacer(),
        const BarreGestes(),
      ]),
    );
    if (cible != CibleReglages.confirmer) return page;
    return _Dialogue(
      page: page,
      alignement: Alignment.center,
      carte: Container(
        margin: const EdgeInsets.symmetric(horizontal: 22),
        padding: const EdgeInsets.fromLTRB(22, 22, 22, 18),
        decoration: BoxDecoration(color: const Color(0xFFE6E7F2), borderRadius: BorderRadius.circular(28)),
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
          const Text('Supprimer les données de l\'application ?', style: TextStyle(fontSize: 20)),
          const SizedBox(height: 12),
          const Text(
            'Les données de cette appli, y compris les fichiers et paramètres, seront supprimées définitivement '
            'de cet appareil',
            style: TextStyle(fontSize: 14.5, color: Color(0xFF3B3B43)),
          ),
          const SizedBox(height: 24),
          _Ajuste(alignement: Alignment.centerRight, enfants: [
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 12),
              decoration:
                  BoxDecoration(borderRadius: BorderRadius.circular(24), border: Border.all(color: const Color(0xFFB4B5C2))),
              child: const Text('Annuler',
                  style: TextStyle(fontSize: 14, fontWeight: FontWeight.w500, color: _accentAndroid)),
            ),
            const SizedBox(width: 14),
            Cible(
              rayon: 30,
              doigt: const Alignment(0.55, 0.75),
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 12),
                decoration: BoxDecoration(color: _accentAndroid, borderRadius: BorderRadius.circular(24)),
                child: const Text('Supprimer',
                    style: TextStyle(fontSize: 14, fontWeight: FontWeight.w500, color: Colors.white)),
              ),
            ),
          ]),
        ]),
      ),
    );
  }
}

// ── Samsung (One UI) ─────────────────────────────────────────────────────────────────────────────────────────────

const _fondSamsung = Color(0xFFF1F1F4);

class _EnTeteSamsung extends StatelessWidget {
  const _EnTeteSamsung(this.titre);

  final String titre;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(16, 10, 16, 12),
        child: Row(children: [
          const Icon(Icons.arrow_back_ios_new_rounded, size: 19),
          const SizedBox(width: 14),
          Expanded(
            child: Text(titre,
                maxLines: 1, overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontSize: 19, fontWeight: FontWeight.w600)),
          ),
        ]),
      );
}

class _CarteSamsung extends StatelessWidget {
  const _CarteSamsung({required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Container(
        margin: const EdgeInsets.symmetric(horizontal: 10),
        decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(24)),
        child: Column(children: [
          for (var i = 0; i < children.length; i++) ...[
            if (i > 0) const Divider(height: 1, thickness: 1, indent: 20, endIndent: 20, color: Color(0xFFEDEDF0)),
            children[i],
          ],
        ]),
      );
}

class _LigneSamsung extends StatelessWidget {
  const _LigneSamsung(this.titre, {this.resume, this.valeur});

  final String titre;
  final String? resume;
  final String? valeur;

  @override
  Widget build(BuildContext context) => Padding(
        padding: EdgeInsets.symmetric(horizontal: 20, vertical: resume == null ? 13 : 10),
        child: Row(children: [
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(titre, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w500, color: Colors.black)),
              if (resume != null) Text(resume!, style: const TextStyle(fontSize: 13, color: Color(0xFF3E7BE0))),
            ]),
          ),
          if (valeur != null) Text(valeur!, style: const TextStyle(fontSize: 14.5, color: _gris)),
        ]),
      );
}

class _SectionSamsung extends StatelessWidget {
  const _SectionSamsung(this.texte);

  final String texte;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(30, 15, 30, 7),
        child: Align(
          alignment: Alignment.centerLeft,
          child: Text(texte,
              style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: Color(0xFF77777F))),
        ),
      );
}

class _ActionSamsung extends StatelessWidget {
  const _ActionSamsung(this.icone, this.texte, {this.actif = true});

  final IconData icone;
  final String texte;
  final bool actif;

  @override
  Widget build(BuildContext context) {
    final encre = actif ? _encre : const Color(0xFFB9B9BF);
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 9),
      child: Column(mainAxisSize: MainAxisSize.min, children: [
        Icon(icone, size: 24, color: encre),
        const SizedBox(height: 4),
        Text(texte, style: TextStyle(fontSize: 12.5, fontWeight: FontWeight.w600, color: encre)),
      ]),
    );
  }
}

class _BarreSamsung extends StatelessWidget {
  const _BarreSamsung({required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.symmetric(vertical: 3),
        decoration: const BoxDecoration(
          color: Color(0xFFFAFAFC),
          border: Border(top: BorderSide(color: Color(0xFFE3E3E8))),
        ),
        child: _Ajuste(ecart: 14, enfants: children),
      );
}

class _InfosSamsung extends StatelessWidget {
  const _InfosSamsung();

  @override
  Widget build(BuildContext context) => ColoredBox(
        color: _fondSamsung,
        child: Column(children: [
          const BarreEtat(),
          const _EnTeteSamsung('Informations sur l\'application'),
          _CarteSamsung(children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 11),
              child: Row(children: [
                IconeYango.dessiner(context, 42, rayon: 0.32),
                const SizedBox(width: 14),
                const Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text('Yango Pro', style: TextStyle(fontSize: 17, fontWeight: FontWeight.w600)),
                  Text('Installée', style: TextStyle(fontSize: 13, color: _gris)),
                ]),
              ]),
            ),
          ]),
          const _SectionSamsung('Confidentialité'),
          const _CarteSamsung(children: [
            _LigneSamsung('Notifications'),
            _LigneSamsung('Autorisations'),
          ]),
          const _SectionSamsung('Utilisation'),
          const _CarteSamsung(children: [
            _LigneSamsung('Données mobiles'),
            _LigneSamsung('Batterie'),
            Cible(
              rayon: 16,
              marge: -2,
              doigt: Alignment(0.5, 0.3),
              child: _LigneSamsung('Stockage', resume: '1,11 Go utilisés'),
            ),
            _LigneSamsung('Mémoire'),
          ]),
          const Spacer(),
          const _BarreSamsung(children: [
            _ActionSamsung(Icons.open_in_new_rounded, 'Ouvrir'),
            _ActionSamsung(Icons.delete_outline_rounded, 'Désinstaller'),
            _ActionSamsung(Icons.block_rounded, 'Forcer l\'arrêt'),
          ]),
        ]),
      );
}

class _StockageSamsung extends StatelessWidget {
  const _StockageSamsung(this.cible);

  final CibleReglages cible;

  @override
  Widget build(BuildContext context) {
    final vide = cible == CibleReglages.cacheVide;
    const effacer = _ActionSamsung(Icons.delete_outline_rounded, 'Supprimer les données');
    final cache = _ActionSamsung(Icons.cleaning_services_outlined, 'Vider le cache', actif: !vide);
    final page = ColoredBox(
      color: _fondSamsung,
      child: Column(children: [
        const BarreEtat(),
        const _EnTeteSamsung('Stockage'),
        _CarteSamsung(children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 16, 20, 18),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              const Text('Stockage interne', style: TextStyle(fontSize: 16, fontWeight: FontWeight.w500)),
              const SizedBox(height: 3),
              const Text('96 Go utilisés sur 128 Go', style: TextStyle(fontSize: 13, color: _gris)),
              const SizedBox(height: 12),
              ClipRRect(
                borderRadius: BorderRadius.circular(6),
                child: const LinearProgressIndicator(
                    value: 0.75, minHeight: 9, color: Color(0xFF3E7BE0), backgroundColor: Color(0xFFE4E4EA)),
              ),
            ]),
          ),
        ]),
        const _SectionSamsung('Espace utilisé'),
        _CarteSamsung(children: [
          const _LigneSamsung('Application', valeur: _tailleAppli),
          const _LigneSamsung('Données', valeur: _tailleDonnees),
          _Resultat(actif: vide, rayon: 14, marge: -2, child: _LigneSamsung('Cache', valeur: _cache(cible))),
          _LigneSamsung('Total', valeur: _total(cible)),
        ]),
        const Spacer(),
        _BarreSamsung(children: [
          cible == CibleReglages.effacerDonnees
              ? const Cible(rayon: 16, marge: 0, doigt: Alignment(0.6, 0.85), child: effacer)
              : effacer,
          cible == CibleReglages.viderCache
              ? Cible(rayon: 16, marge: 0, doigt: const Alignment(0.6, 0.85), child: cache)
              : cache,
        ]),
        const ColoredBox(color: Color(0xFFFAFAFC), child: Center(child: BarreGestes())),
      ]),
    );
    if (cible != CibleReglages.confirmer) return page;
    return _Dialogue(
      page: page,
      alignement: const Alignment(0, 0.94),
      carte: Container(
        margin: const EdgeInsets.symmetric(horizontal: 12),
        padding: const EdgeInsets.fromLTRB(24, 24, 24, 12),
        decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(28)),
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
          const Text(
            'Toutes les données de ces applications seront supprimées définitivement. Sont inclus tous les fichiers, '
            'paramètres, comptes, bases de données, etc.',
            style: TextStyle(fontSize: 15.5, height: 1.35),
          ),
          const SizedBox(height: 18),
          Row(children: [
            const Expanded(
              child: Center(child: Text('Annuler', style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700))),
            ),
            Container(width: 1, height: 18, color: const Color(0xFFDADADF)),
            const Expanded(
              child: Cible(
                rayon: 22,
                marge: -2,
                doigt: Alignment(0.6, 0.5),
                child: Padding(
                  padding: EdgeInsets.symmetric(vertical: 13),
                  child: Center(
                    child: Text('Supprimer',
                        style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700, color: Color(0xFFE0453A))),
                  ),
                ),
              ),
            ),
          ]),
        ]),
      ),
    );
  }
}

// ── Communs ──────────────────────────────────────────────────────────────────────────────────────────────────────

/// Rangée de boutons réduite si besoin : la police choisie sur le téléphone peut être très large.
class _Ajuste extends StatelessWidget {
  const _Ajuste({required this.enfants, this.ecart = 0, this.alignement = Alignment.center});

  final List<Widget> enfants;
  final double ecart;
  final Alignment alignement;

  @override
  Widget build(BuildContext context) => Align(
        alignment: alignement,
        heightFactor: 1,
        child: FittedBox(
          fit: BoxFit.scaleDown,
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            for (var i = 0; i < enfants.length; i++) ...[
              if (i > 0 && ecart > 0) SizedBox(width: ecart),
              enfants[i],
            ],
          ]),
        ),
      );
}

/// Page assombrie sous une fenêtre de confirmation.
class _Dialogue extends StatelessWidget {
  const _Dialogue({required this.page, required this.carte, required this.alignement});

  final Widget page;
  final Widget carte;
  final Alignment alignement;

  @override
  Widget build(BuildContext context) => Stack(fit: StackFit.expand, children: [
        page,
        const ColoredBox(color: Color(0x8C000000)),
        Align(alignment: alignement, child: carte),
      ]);
}

/// Preuve que le geste a réussi : cadre vert et coche.
class _Resultat extends StatelessWidget {
  const _Resultat({required this.actif, required this.child, this.rayon = 14, this.marge = -1});

  final bool actif;
  final Widget child;
  final double rayon;
  final double marge;

  @override
  Widget build(BuildContext context) {
    if (!actif) return child;
    const vert = Color(0xFF1E9E52);
    return Stack(clipBehavior: Clip.none, children: [
      child,
      Positioned.fill(
        left: -marge,
        right: -marge,
        top: -marge,
        bottom: -marge,
        child: DecoratedBox(
          decoration: BoxDecoration(
            color: vert.withValues(alpha: 0.08),
            borderRadius: BorderRadius.circular(rayon),
            border: Border.all(color: vert, width: 3.5),
          ),
        ),
      ),
      const Positioned(
        right: 74,
        top: 0,
        bottom: 0,
        child: Icon(Icons.check_circle_rounded, size: 30, color: vert),
      ),
    ]);
  }
}
