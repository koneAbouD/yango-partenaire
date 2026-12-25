# ADR 0038 — Réparation guidée de Yango Pro

- Statut : accepté — 25 décembre 2026.

## Contexte
Quand Yango Pro bloque, vider son cache ou effacer ses données la remet souvent en marche. Android et iOS interdisent
à une application d'effacer les données d'une autre. Un service d'accessibilité qui appuierait à la place du
chauffeur serait fragile et exposerait à un refus de Google Play ; la gestion complète du téléphone ne convient pas à
des téléphones personnels.

## Décision
- Accueil du chauffeur → « Plus » → « Réparer Yango Pro ». L'application ouvre la fiche de Yango Pro dans les réglages
  du téléphone et montre où appuyer ; le chauffeur fait le geste.
- Trois étapes, la suivante seulement si le problème continue : **vider le cache** (sans danger), **effacer les
  données**, **réinstaller**. Les deux dernières déconnectent de Yango Pro : le chauffeur confirme d'abord qu'il a
  accès à son numéro Yango.
- **Guide illustré** : un geste par image, depuis le menu du téléphone (Paramètres, Applications, Yango Pro…). Le bouton
  « Ouvrir les réglages » reste un raccourci vers la fiche de Yango Pro ; le guide reprend alors à cet écran. Les écrans reprennent la disposition et les mots
  exacts d'Android 16 et de One UI 9 en français ; le modèle montré suit la marque du téléphone et le chauffeur peut
  en changer. La vraie icône de Yango Pro est lue sur le téléphone ; à défaut, un dessin neutre, jamais une copie du
  logo. Tout est dessiné par Flutter : net partout, aucune image à télécharger.
- iPhone : pas de cache à vider, seulement la réinstallation.
- Canal natif `ci.tmk.partenaire/yango_pro` (`YangoPro.kt`, `AppDelegate.swift`), sans nouvelle dépendance. Identifiant
  Google Play : `com.yango.driver` ; l'ancien, `ru.yandex.taximeter`, est aussi reconnu. À garder identiques dans
  `YangoPro.kt` et les `<queries>` du manifeste. Aucune permission ajoutée.
- L'ouverture des réglages et du magasin passe par `GestionnaireSession.sortieAttendue`.

## Limites
- L'application ne peut pas savoir si le cache a vraiment été vidé.
- Les libellés varient selon la marque et la version : seuls Samsung et Android d'origine ont leurs écrans. Tecno,
  Infinix, Itel ou Xiaomi voient ceux d'Android d'origine, à confirmer sur de vrais téléphones.
- Les écrans de Google Play et de l'iPhone, le menu du téléphone et les pages « Paramètres » et « Applications » de
  Samsung sont des illustrations, non relevées sur un appareil. Les tailles
  affichées sont des exemples.
- Rien n'est envoyé au serveur : la gestion ne voit pas les réparations.
