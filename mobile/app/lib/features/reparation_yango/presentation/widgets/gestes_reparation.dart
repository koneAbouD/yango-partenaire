import '../../domain/entities/etat_yango_pro.dart';
import 'ecrans_magasin.dart';
import 'ecrans_reglages.dart';
import 'guide_visuel.dart';

/// Gestes de chaque étape, avec les mots exacts affichés par le téléphone.
List<Geste> gestesCache(ModeleReglages modele) => [
      ..._chemin(modele),
      Geste(
        'Touchez « Vider le cache »',
        EcranReglages(modele: modele, cible: CibleReglages.viderCache),
        astuce: 'Ne touchez pas « ${_effacer(modele)} ».',
      ),
      Geste(
        'C\'est fait : le cache est à 0',
        EcranReglages(modele: modele, cible: CibleReglages.cacheVide),
        astuce: 'Revenez dans Partenaire TMK.',
      ),
    ];

List<Geste> gestesDonnees(ModeleReglages modele) => [
      ..._chemin(modele),
      Geste(
        'Touchez « ${_effacer(modele)} »',
        EcranReglages(modele: modele, cible: CibleReglages.effacerDonnees),
      ),
      Geste(
        'Touchez « Supprimer »',
        EcranReglages(modele: modele, cible: CibleReglages.confirmer),
        astuce: 'Puis revenez dans Partenaire TMK.',
      ),
    ];

const gestesGooglePlay = [
  Geste(
    'Touchez « Mettre à jour »',
    EcranPlay(CiblePlay.mettreAJour),
    astuce: 'Puis essayez Yango Pro. Le bouton n\'est pas là ? Passez à l\'image suivante.',
  ),
  Geste('Touchez « Désinstaller »', EcranPlay(CiblePlay.desinstaller), astuce: 'Confirmez si le téléphone le demande.'),
  Geste('Touchez « Installer »', EcranPlay(CiblePlay.installer), astuce: 'Attendez la fin, puis revenez ici.'),
];

const gestesIphone = [
  Geste(
    'Gardez le doigt sur Yango Pro, puis « Supprimer l\'app »',
    EcranIphone(CibleIphone.menu),
    astuce: 'Sur l\'écran d\'accueil de l\'iPhone.',
    iphone: true,
  ),
  Geste('Touchez « Supprimer »', EcranIphone(CibleIphone.confirmer), iphone: true),
  Geste(
    'Réinstallez Yango Pro',
    EcranIphone(CibleIphone.appStore),
    astuce: 'Revenez ici, puis ouvrez l\'App Store avec le bouton ci-dessous.',
    iphone: true,
  ),
];

String _effacer(ModeleReglages modele) => switch (modele) {
      ModeleReglages.samsung => 'Supprimer les données',
      ModeleReglages.android => 'Vider l\'espace de stockage',
    };

/// Du menu du téléphone à la page « Stockage » de Yango Pro.
List<Geste> _chemin(ModeleReglages modele) => [
      Geste(
        'Ouvrez le menu du téléphone',
        EcranReglages(modele: modele, cible: CibleReglages.menu),
        astuce: 'Sur l\'écran d\'accueil, glissez le doigt vers le haut.',
      ),
      Geste('Touchez « Paramètres »', EcranReglages(modele: modele, cible: CibleReglages.parametres)),
      Geste(
        'Touchez « Applications »',
        EcranReglages(modele: modele, cible: CibleReglages.applications),
        astuce: 'Descendez dans la liste si vous ne le voyez pas.',
      ),
      if (modele == ModeleReglages.android)
        Geste(
          'Touchez « Toutes les applis »',
          EcranReglages(modele: modele, cible: CibleReglages.toutesApplis),
          astuce: 'Ou « Voir toutes les applis ».',
        ),
      Geste(
        'Touchez « Yango Pro »',
        EcranReglages(modele: modele, cible: CibleReglages.yangoPro),
        astuce: 'Descendez : elle est vers la fin de la liste.',
      ),
      _stockage(modele),
    ];

Geste _stockage(ModeleReglages modele) => switch (modele) {
      ModeleReglages.samsung => const Geste(
          'Touchez « Stockage »',
          EcranReglages(modele: ModeleReglages.samsung, cible: CibleReglages.stockage),
          astuce: 'Descendez un peu si vous ne le voyez pas.',
          raccourci: true,
        ),
      ModeleReglages.android => const Geste(
          'Touchez « Espace de stockage et cache »',
          EcranReglages(modele: ModeleReglages.android, cible: CibleReglages.stockage),
          astuce: 'Sur certains téléphones : « Stockage ».',
          raccourci: true,
        ),
    };
