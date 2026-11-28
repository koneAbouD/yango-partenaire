#!/usr/bin/env bash
# Valide ou refuse les connexions sur un nouveau téléphone (ADR 0017) en attendant l'écran « Connexions » du
# back-office. Passe par l'API, comme le back-office : mêmes règles, décision tracée dans l'audit.
#
# Usage :
#   scripts/valider-connexions.sh                  liste les demandes en attente, puis propose d'en traiter une
#   scripts/valider-connexions.sh accepter <id>    accepte une demande
#   scripts/valider-connexions.sh refuser <id>     refuse une demande
#
# Compte : un compte de la gestion (ADMIN, GESTIONNAIRE ou SUPERVISEUR du client partenaire-backend).
#   PARTENAIRE_IDENTIFIANT  identifiant (demandé s'il manque)
#   PARTENAIRE_MOT_DE_PASSE mot de passe (demandé sans écho s'il manque ; jamais affiché)
#   PARTENAIRE_API          URL de l'API (défaut : http://localhost:8084/api/v1)
set -euo pipefail

API="${PARTENAIRE_API:-http://localhost:8084/api/v1}"

for outil in curl jq; do
  command -v "$outil" >/dev/null || { echo "Outil manquant : $outil" >&2; exit 1; }
done

# Appel de l'API : imprime le corps ; en cas d'erreur, le message du backend (problem+json) et sortie.
appeler() {
  local methode="$1" chemin="$2" corps="${3:-}" reponse statut
  local args=(-sS -X "$methode" "$API$chemin" -H "Accept: application/json" -w $'\n%{http_code}')
  [[ -n "${JETON:-}" ]] && args+=(-H "Authorization: Bearer $JETON")
  [[ -n "$corps" ]] && args+=(-H "Content-Type: application/json" --data-binary @-)
  reponse=$(printf '%s' "$corps" | curl "${args[@]}") || { echo "API injoignable : $API" >&2; exit 1; }
  statut="${reponse##*$'\n'}"
  reponse="${reponse%$'\n'*}"
  if (( statut >= 400 )); then
    echo "Erreur $statut : $(jq -r '.detail // .message // .title // "réponse inattendue"' <<<"$reponse" 2>/dev/null || echo "$reponse")" >&2
    exit 1
  fi
  printf '%s' "$reponse"
}

connecter() {
  local identifiant="${PARTENAIRE_IDENTIFIANT:-}" mot_de_passe="${PARTENAIRE_MOT_DE_PASSE:-}"
  while [[ -z "$identifiant" ]]; do read -rp "Identifiant de gestion (ex. partenaire.gestionnaire) : " identifiant; done
  while [[ -z "$mot_de_passe" ]]; do read -rsp "Mot de passe : " mot_de_passe; echo; done
  JETON=$(appeler POST /auth/connexion \
      "$(jq -n --arg i "$identifiant" --arg m "$mot_de_passe" '{identifiant: $i, motDePasse: $m}')" | jq -r .jetonAcces)
  unset mot_de_passe
}

lister() {
  appeler GET /demandes-connexion
}

afficher() {
  local demandes="$1"
  if [[ $(jq length <<<"$demandes") == 0 ]]; then
    echo "Aucune connexion en attente."
    return 1
  fi
  echo
  jq -r 'to_entries[] | .value as $d
         | "  \(.key + 1). \($d.nom) · \($d.role) · \($d.telephone) · \($d.appareil // "Nouveau téléphone")"
           + "\n     demandée \($d.creeLe | sub("\\.[0-9]+"; "") | fromdateiso8601 | localtime | strftime("%H:%M")),"
           + " expire \($d.expireLe | sub("\\.[0-9]+"; "") | fromdateiso8601 | localtime | strftime("%H:%M"))"
           + "\n     id \($d.id)"' <<<"$demandes"
  echo
}

decider() {
  local action="$1" id="$2"
  case "$action" in
    accepter) appeler POST "/demandes-connexion/$id/acceptation" >/dev/null; echo "Connexion acceptée : le téléphone s'ouvre à sa prochaine vérification (4 s)." ;;
    refuser)  appeler POST "/demandes-connexion/$id/refus" >/dev/null; echo "Connexion refusée." ;;
    *) echo "Action inconnue : $action (accepter ou refuser)" >&2; exit 1 ;;
  esac
}

connecter

if [[ $# -ge 2 ]]; then
  decider "$1" "$2"
  exit 0
fi

demandes=$(lister)
afficher "$demandes" || exit 0

echo "Ne validez qu'une demande attendue : appelez la personne en cas de doute."
read -rp "Numéro de la demande à traiter (Entrée pour quitter) : " choix
[[ -z "$choix" ]] && exit 0
[[ "$choix" =~ ^[0-9]+$ ]] && (( choix >= 1 && choix <= $(jq length <<<"$demandes") )) \
  || { echo "Numéro invalide." >&2; exit 1; }
id=$(jq -r ".[$((choix - 1))].id" <<<"$demandes")
nom=$(jq -r ".[$((choix - 1))].nom" <<<"$demandes")
read -rp "Accepter ou refuser la connexion de $nom ? [a/r] " reponse
case "$reponse" in
  a|A) decider accepter "$id" ;;
  r|R) decider refuser "$id" ;;
  *) echo "Rien n'a été fait." ;;
esac
