#!/bin/sh
# Configuration de Keycloak pour l'authentification par le backend (ADR 0013), rejouable sans effet de bord :
#   1. secrets des clients confidentiels partenaire-backend et partenaire-admin, lus dans l'environnement ;
#   2. échange de jetons : partenaire-admin peut émettre, après vérification d'un code OTP par le backend, des
#      jetons pour un utilisateur sans connaître son mot de passe (impersonation), à destination de
#      partenaire-backend.
# Lancé par le service Compose « keycloak-config » après le démarrage de Keycloak.
set -eu

KC_URL=${KC_URL:-http://keycloak:8080}
REALM=${REALM:-partenaire}
: "${KC_ADMIN:?}" "${KC_ADMIN_PASSWORD:?}" "${KEYCLOAK_CLIENT_SECRET:?}" "${KEYCLOAK_ADMIN_CLIENT_SECRET:?}"

command -v jq >/dev/null 2>&1 || apk add --no-cache curl jq >/dev/null

echo "Attente de Keycloak sur $KC_URL…"
until curl -sf "$KC_URL/realms/$REALM" >/dev/null; do sleep 3; done

JETON=$(curl -sf -d client_id=admin-cli -d grant_type=password \
    --data-urlencode "username=$KC_ADMIN" --data-urlencode "password=$KC_ADMIN_PASSWORD" \
    "$KC_URL/realms/master/protocol/openid-connect/token" | jq -r .access_token)
API="$KC_URL/admin/realms/$REALM"

appel() { # méthode chemin [corps]
    if [ $# -ge 3 ]; then
        curl -sf -X "$1" -H "Authorization: Bearer $JETON" -H 'Content-Type: application/json' "$API$2" -d "$3"
    else
        curl -sf -X "$1" -H "Authorization: Bearer $JETON" "$API$2"
    fi
}

id_client() { appel GET "/clients?clientId=$1" | jq -r '.[0].id'; }

BACKEND=$(id_client partenaire-backend)
ADMIN=$(id_client partenaire-admin)
GESTION_REALM=$(id_client realm-management)
[ "$BACKEND" != null ] && [ "$ADMIN" != null ] || { echo "Clients partenaire-backend / partenaire-admin absents du realm"; exit 1; }

# 1. Secrets
appel GET "/clients/$BACKEND" | jq --arg s "$KEYCLOAK_CLIENT_SECRET" '.secret = $s' > /tmp/client.json
appel PUT "/clients/$BACKEND" "$(cat /tmp/client.json)" >/dev/null
appel GET "/clients/$ADMIN" | jq --arg s "$KEYCLOAK_ADMIN_CLIENT_SECRET" '.secret = $s' > /tmp/client.json
appel PUT "/clients/$ADMIN" "$(cat /tmp/client.json)" >/dev/null
echo "Secrets des clients partenaire-backend et partenaire-admin appliqués"

# 2. Permissions fines : leur activation crée l'autorisation du client realm-management, qui porte la politique
#    « le client partenaire-admin » attachée aux permissions d'impersonation et d'échange de jetons.
AUTHZ="/clients/$GESTION_REALM/authz/resource-server"
politique() {
    id=$(appel GET "$AUTHZ/policy?name=client-partenaire-admin&exact=true" | jq -r '.[0].id // empty')
    [ -n "$id" ] || id=$(appel POST "$AUTHZ/policy/client" \
        "{\"name\":\"client-partenaire-admin\",\"logic\":\"POSITIVE\",\"clients\":[\"$ADMIN\"]}" | jq -r .id)
    echo "$id"
}

autoriser() { # identifiant de permission
    permission=$(appel GET "$AUTHZ/permission/scope/$1")
    ressources=$(appel GET "$AUTHZ/policy/$1/resources" | jq '[.[]._id]')
    portees=$(appel GET "$AUTHZ/policy/$1/scopes" | jq '[.[].id]')
    corps=$(echo "$permission" | jq --arg p "$POLITIQUE" --argjson r "$ressources" --argjson s "$portees" \
        '{id, name, type, logic, decisionStrategy: "AFFIRMATIVE", resources: $r, scopes: $s, policies: [$p]}')
    appel PUT "$AUTHZ/permission/scope/$1" "$corps" >/dev/null
}

IMPERSONATION=$(appel PUT "/users-management-permissions" '{"enabled":true}' | jq -r '.scopePermissions.impersonate')
ECHANGE=$(appel PUT "/clients/$BACKEND/management/permissions" '{"enabled":true}' | jq -r '.scopePermissions["token-exchange"]')
POLITIQUE=$(politique)
autoriser "$IMPERSONATION"
autoriser "$ECHANGE"
echo "Échange de jetons autorisé : partenaire-admin → partenaire-backend (impersonation)"
