# ADR 0022 — Recherche de véhicule par plaque, quelle que soit la ponctuation

- Statut : accepté — 27 novembre 2026. Complète les ADR 0016 (changement de véhicule), 0019 (véhicule apporté),
  0020 (saisies) et 0021 (copie locale du parc).

## Contexte
Une plaque s'écrit `AB-123-AB-01`, `AB 123 AB 01`, `AB123AB01`, ou avec d'autres séparateurs. Chacune de ces
écritures doit retrouver le véhicule, que la plaque soit stockée avec ou sans ponctuation, dans la base locale comme
chez Yango. Or la recherche texte de `cars/list` compare les caractères tels quels.

## Décisions
`RechercheVehiculeService.parPlaque`, utilisé par le changement de véhicule et par la création du véhicule d'un
dossier (pour ne pas créer un doublon) :
1. **Base locale** : `vehicule_parc` sur la plaque normalisée (majuscules, sans espaces ni ponctuation).
2. **Yango**, sinon, en essayant tour à tour (`Immatriculations.variantesRecherche`) : la saisie telle quelle, la
   plaque normalisée, ses groupes séparés par des tirets puis par des espaces (découpés selon le format reconnu :
   `AB-123-AB-01`, `123456-WW-CI-01`, `1234-AB-01`), enfin son plus long groupe de chiffres, qui retrouve la plaque
   quelle que soit sa ponctuation chez Yango.
3. Chaque résultat n'est retenu que si sa plaque normalisée est celle cherchée ; la recherche s'arrête au premier
   trouvé. Trois à cinq appels au plus, dans le plafond de débit de la Fleet API.

L'API accepte une plaque avec toute ponctuation (seuls les chevrons sont refusés) ; le format est contrôlé après
normalisation (ADR 0020). L'application mobile retire la ponctuation pendant la frappe.

## Conséquences
- Un véhicule absent de la copie locale (ajouté depuis la dernière synchronisation) est trouvé chez Yango.
- Un véhicule supprimé chez Yango mais encore dans la copie locale est trouvé localement : la liaison échoue alors
  chez Yango et le chauffeur reçoit le refus ; la synchronisation suivante le retire.
