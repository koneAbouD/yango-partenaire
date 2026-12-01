# ADR 0033 — Marque et modèle choisis dans des listes

- Statut : accepté — 1er décembre 2026. Complète les ADR 0019 (inscription du véhicule) et 0031 (modification).

## Contexte
La création d'un véhicule chez Yango (`POST /v2/parks/vehicles/car`) attend `vehicle_specifications.brand` et
`.model` sous forme de chaînes, écrites comme dans le catalogue de Yango (exemples de la documentation :
« Mercedes-Benz », « E-klasse »). La saisie libre produisait des variantes (« toyota », « Mercedes », « Corola ») :
véhicules mal rattachés dans Yango, voire refusés. La Fleet API ne publie pas de liste des marques et modèles.

## Décisions
- Marque et modèle se choisissent dans deux listes déroulantes liées (le modèle dépend de la marque, et se vide
  si la nouvelle marque ne le propose pas), dans les quatre formulaires qui partagent `ChampsVehicule` : ajout d'un
  chauffeur et d'un véhicule (back-office), inscription et demande de véhicule du prospecteur, modification.
- Ces listes (`ListeDeroulantePremium`) se filtrent pendant la frappe, sans tenir compte de la casse ni des accents
  (ce qui commence par le texte d'abord) ; taper une option en entier la choisit, un texte qui n'en est pas une
  laisse le champ vide et le formulaire le refuse.
- Les listes viennent de `CatalogueVehicules` (domaine Flutter, `features/vehicule`), embarqué dans l'application
  pour que l'inscription hors ligne du prospecteur reste possible. Il reprend les libellés de Yango pour les
  véhicules courants du parc ivoirien ; une marque ou un modèle manquant s'y ajoute, écrit exactement comme Yango
  l'affiche dans la fiche du véhicule.
- Modification d'un véhicule existant : la marque et le modèle lus chez Yango sont ramenés au libellé du catalogue
  (casse, espaces, tirets) ; absents du catalogue, ils restent proposés en fin de liste pour ne pas être perdus
  (le modèle seulement avec sa marque d'origine).
- Les couleurs restent la liste fermée de Yango (ADR 0019) ; la boîte, les quatre valeurs de `transmission`
  ramenées à deux choix.

## Conséquences
- Un véhicule d'une marque absente du catalogue ne peut pas être créé tant qu'elle n'y est pas ajoutée (nouvelle
  version de l'application) : c'est voulu, la sûreté du rattachement chez Yango passant avant.
- Le backend accepte toujours toute chaîne valide (`Saisies`) : les brouillons hors ligne déjà enregistrés et les
  véhicules importés de Yango ne sont pas refusés.
