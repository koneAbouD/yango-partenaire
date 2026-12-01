# ADR 0034 — Création et modification des chauffeurs et véhicules en pleine page

- Statut : accepté — 1er décembre 2026. Complète les ADR 0023 (ajout par la gestion), 0026 et 0031 (modification).

## Contexte
Ajouter ou modifier un chauffeur ou un véhicule ouvrait une fenêtre par-dessus la page. Ces formulaires sont
longs (identité, permis, véhicule, chauffeur à lier) : la fenêtre défilait, cachait ses boutons en bas et laissait
peu de largeur aux champs côte à côte.

## Décisions
- Les quatre formulaires (ajouter un chauffeur, modifier un chauffeur, ajouter un véhicule, modifier un véhicule)
  s'ouvrent en pleine page (`PageFormulaireGestion`, `ouvrirPageFormulaire`) : en-tête avec retour, pastille,
  titre et sous-titre ; formulaire dans une large carte (820 px au plus), sections numérotées séparées d'un filet ;
  « Annuler » et le bouton principal dans une barre fixée en bas, toujours visibles.
- Dans le back-office, la page s'empile dans la zone de contenu : le menu latéral et les onglets restent à
  portée. Sur mobile (modification par le prospecteur), elle occupe l'écran, hors barres système.
- Pendant l'envoi, le retour est bloqué. Les fonctions d'ouverture (`ajouterChauffeur`, `modifierChauffeur`,
  `ajouterVehicule`, `modifierVehicule`) gardent leur signature et leur résultat : les appelants ne changent pas.
- Les petites confirmations (avance, encaissement, affectation de véhicule, paramètres de crédit…) restent en
  fenêtre : elles tiennent en quelques champs.

## Conséquences
- La page n'a pas d'adresse propre : un rechargement du navigateur la ferme et ramène à la liste ou à la fiche.
