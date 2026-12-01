# ADR 0034 — Formulaires de création et de modification en pleine page

- Statut : accepté — 1er décembre 2026. Complète les ADR 0023 (ajout par la gestion), 0026 et 0031 (modification).

## Contexte
Ajouter ou modifier un chauffeur ou un véhicule ouvrait une fenêtre par-dessus la page. Ces formulaires sont
longs (identité, permis, véhicule, chauffeur à lier) : la fenêtre défilait, cachait ses boutons en bas et laissait
peu de largeur aux champs côte à côte.

## Décisions
- Les formulaires de création et de modification s'ouvrent en pleine page : ajouter ou modifier un chauffeur,
  ajouter ou modifier un véhicule (gestion), nouveau véhicule (prospecteur), nouveau prospecteur, nouvelle
  promotion, modification d'un niveau de fidélité, saisie d'une avance, encaissement en espèces, paramètres de
  crédit d'un chauffeur (ces trois derniers, plus courts, dans une carte de 640 px). Ils utilisent `PageFormulaireGestion` et `ouvrirPageFormulaire` : en-tête avec retour, pastille,
  titre et sous-titre ; fond du thème ; formulaire dans une large carte (820 px au plus), sections numérotées séparées d'un filet ;
  « Annuler » et le bouton principal dans une barre fixée en bas, toujours visibles.
- Dans le back-office, la page s'empile dans la zone de contenu : le menu latéral et les onglets restent à
  portée. Sur mobile (modification par le prospecteur), elle occupe l'écran, hors barres système.
- Pendant l'envoi, le retour est bloqué. Les fonctions d'ouverture (`ajouterChauffeur`, `modifierChauffeur`,
  `ajouterVehicule`, `modifierVehicule`) gardent leur signature et leur résultat : les appelants ne changent pas.
- Restent en fenêtre les confirmations et choix rapides : affectation d'un véhicule, refus avec motif, choix d'un
  canal, abandon d'une saisie en cours. Un prospecteur ne se modifie que par l'interrupteur
  « création directe » de sa ligne, une promotion que par son activation : pas de formulaire à déplacer.

## Conséquences
- La page n'a pas d'adresse propre : un rechargement du navigateur la ferme et ramène à la liste ou à la fiche.
