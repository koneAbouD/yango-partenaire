# ADR 0042 — Un seul téléphone par compte, retour sur l'ancien validé par le back-office

- Statut : accepté — 26 décembre 2026. Complète les ADR 0017, 0018, 0029 et 0037.

## Contexte
Une connexion sur un nouveau téléphone fermait déjà la session d'appareil de l'ancien (ADR 0029), mais ses jetons
Keycloak servaient encore jusqu'à leur fin, et il restait autorisé : son numéro suffisait pour s'y reconnecter, sans
validation. Un téléphone perdu, volé ou vendu gardait donc un accès.

## Décisions
- Dès que la session s'ouvre sur un autre téléphone, l'ancien est fermé : session d'appareil révoquée, téléphone plus
  autorisé, demandes en attente closes, jetons refusés (401 `TELEPHONE_REMPLACE`), rafraîchissement compris. Tant que
  la nouvelle connexion n'est pas validée, l'ancien téléphone garde sa session.
- `telephone_remplace` date la bascule d'après le premier jeton du nouveau téléphone, donc à l'horloge de Keycloak :
  ce jeton reste valable, les précédents non. Une reconnexion sur le même téléphone ne ferme rien.
- L'ancien téléphone affiche pourquoi et revient à la saisie du numéro, sans passer par le code d'accès.
- S'y reconnecter crée toujours une demande, motif `ANCIEN_TELEPHONE`, réservée au **back-office** (gestionnaire,
  superviseur ou administrateur) : le prospecteur ne la voit pas. Acceptée, elle ferme l'autre téléphone.
- Un téléphone jamais vu garde la règle de l'ADR 0017 (prospecteur, superviseur ou gestion).
- Notifications push : le dernier téléphone enregistré remplace les autres.
- Migration `V25` : les anciens téléphones d'un compte dont la session est ouverte ailleurs ne sont plus autorisés.

## Conséquences et limites
- L'ancien téléphone quitte la page affichée à son prochain appel au serveur, cinq minutes au plus tard.
- Les jetons sont datés à la seconde : un jeton de l'ancien téléphone émis dans la seconde même de la bascule passe
  encore, jusqu'au prochain verrouillage au plus tard.
- Réinstaller l'application en fait un nouveau téléphone (ADR 0017), que le prospecteur peut valider.
