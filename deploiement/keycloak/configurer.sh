#!/bin/sh
# Clients de l'application Partenaire dans un realm existant (REALM). Appelé par creer-realm.sh ; rejouable :
#   1. client confidentiel partenaire-backend (connexion par mot de passe, rafraîchissement), ses rôles
#      ADMIN, GESTIONNAIRE, SUPERVISEUR, CHAUFFEUR et PROSPECTEUR (rôles du client : aucun droit VTC ne donne
#      accès à Partenaire), et le claim « telephone » ;
#   2. compte de service partenaire-admin : gestion des comptes, et émission de jetons après un code OTP
#      (échange de jetons par impersonation, vers partenaire-backend) ;
#   3. permissions d'impersonation et d'échange de jetons : la politique « client partenaire-admin » est AJOUTÉE
#      à celles déjà en place (un realm partagé, comme vtc-manager, peut en avoir d'autres), jamais substituée.
# Prérequis Keycloak : options token-exchange et admin-fine-grained-authz:v1 (connexion par code OTP).
set -eu

KC_URL=${KC_URL:-http://localhost:8080}
REALM=${REALM:-vtc-manager}
CLIENT=${KEYCLOAK_CLIENT_ID:-partenaire-backend}
ADMIN_CLIENT=${KEYCLOAK_ADMIN_CLIENT_ID:-partenaire-admin}
: "${KC_ADMIN:?}" "${KC_ADMIN_PASSWORD:?}" "${KEYCLOAK_CLIENT_SECRET:?}" "${KEYCLOAK_ADMIN_CLIENT_SECRET:?}"

command -v jq >/dev/null 2>&1 || apk add --no-cache curl jq >/dev/null

# Attente bornée (KC_ATTENTE secondes, 120 par défaut) : une adresse fausse échoue au lieu d'attendre sans fin.
ATTENTE=${KC_ATTENTE:-120}
echo "Attente de Keycloak sur $KC_URL (realm $REALM, ${ATTENTE} s au plus)…"
debut=$(date +%s)
until code=$(curl -s -o /dev/null -w '%{http_code}' "$KC_URL/realms/$REALM") && [ "$code" = 200 ]; do
    if [ $(( $(date +%s) - debut )) -ge "$ATTENTE" ]; then
        echo "Keycloak injoignable sur $KC_URL/realms/$REALM (dernier code HTTP : ${code:-aucun})." >&2
        echo "000 : hôte ou port inaccessible (sur le VPS : --network opt_infra_net et KC_URL=http://keycloak:8080/keycloak) ;" >&2
        echo "404 : chemin relatif (KC_HTTP_RELATIVE_PATH) ou realm absent." >&2
        exit 1
    fi
    sleep 3
done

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

id_client() { appel GET "/clients?clientId=$1" | jq -r '.[0].id // empty'; }

# Crée le client s'il manque, puis aligne ses réglages et son secret.
client() { # clientId secret description directAccess serviceAccount
    corps=$(jq -n --arg id "$1" --arg s "$2" --arg d "$3" --argjson ropc "$4" --argjson sa "$5" '{
        clientId: $id, name: $id, description: $d, enabled: true, protocol: "openid-connect",
        publicClient: false, clientAuthenticatorType: "client-secret", secret: $s,
        standardFlowEnabled: false, implicitFlowEnabled: false, directAccessGrantsEnabled: $ropc,
        serviceAccountsEnabled: $sa, fullScopeAllowed: true}')
    id=$(id_client "$1")
    if [ -z "$id" ]; then
        appel POST "/clients" "$corps" >/dev/null
        id=$(id_client "$1")
    else
        appel PUT "/clients/$id" "$(appel GET "/clients/$id" | jq --argjson c "$corps" '. + $c')" >/dev/null
    fi
    echo "$id"
}

BACKEND=$(client "$CLIENT" "$KEYCLOAK_CLIENT_SECRET" \
    "Partenaire : connexion par mot de passe et rafraîchissement, par le backend uniquement" true false)
ADMIN=$(client "$ADMIN_CLIENT" "$KEYCLOAK_ADMIN_CLIENT_SECRET" \
    "Partenaire : comptes et jetons après un code OTP (échange de jetons)" false true)
echo "Clients $CLIENT et $ADMIN_CLIENT en place"

# offline_access (session hors ligne après une connexion par mot de passe)
OFFLINE=$(appel GET "/client-scopes" | jq -r '.[] | select(.name == "offline_access") | .id')
[ -z "$OFFLINE" ] || appel PUT "/clients/$BACKEND/optional-client-scopes/$OFFLINE" >/dev/null
# Keycloak 26.8+ : l'API d'administration exige le scope kc-admin-api (absent des versions antérieures).
SCOPE_ADMIN=$(appel GET "/client-scopes" | jq -r '.[] | select(.name == "kc-admin-api") | .id')
[ -z "$SCOPE_ADMIN" ] || appel PUT "/clients/$ADMIN/default-client-scopes/$SCOPE_ADMIN" >/dev/null

# Rôles de l'application, portés par le client
for role in ADMIN GESTIONNAIRE SUPERVISEUR CHAUFFEUR PROSPECTEUR; do
    appel GET "/clients/$BACKEND/roles/$role" >/dev/null 2>&1 \
        || appel POST "/clients/$BACKEND/roles" "{\"name\":\"$role\",\"description\":\"Partenaire Yango\"}" >/dev/null
done

# Claim « telephone » (attribut utilisateur) sur les jetons des deux clients
for c in "$BACKEND" "$ADMIN"; do
    if [ -z "$(appel GET "/clients/$c/protocol-mappers/models" | jq -r '.[] | select(.name == "telephone") | .id')" ]; then
        appel POST "/clients/$c/protocol-mappers/models" '{"name":"telephone","protocol":"openid-connect",
            "protocolMapper":"oidc-usermodel-attribute-mapper","config":{"user.attribute":"telephone",
            "claim.name":"telephone","jsonType.label":"String","access.token.claim":"true",
            "id.token.claim":"false","userinfo.token.claim":"true"}}' >/dev/null
    fi
done
echo "Rôles ADMIN, GESTIONNAIRE, SUPERVISEUR, CHAUFFEUR, PROSPECTEUR et claim telephone en place"

# Rôles d'administration du compte de service
GESTION_REALM=$(id_client realm-management)
UTILISATEUR_SERVICE=$(appel GET "/clients/$ADMIN/service-account-user" | jq -r .id)
ROLES=$(appel GET "/clients/$GESTION_REALM/roles" | jq '[.[] | select(.name | IN("manage-users",
    "view-users", "query-users", "view-realm", "view-clients", "query-clients", "impersonation"))]')
appel POST "/users/$UTILISATEUR_SERVICE/role-mappings/clients/$GESTION_REALM" "$ROLES" >/dev/null

# Permissions fines : leur activation crée l'autorisation du client realm-management. Sans les options
# token-exchange et admin-fine-grained-authz:v1, Keycloak refuse : la connexion par mot de passe fonctionne
# déjà, seule la connexion par code OTP attend ces options.
AUTHZ="/clients/$GESTION_REALM/authz/resource-server"
if ! REPONSE=$(appel PUT "/users-management-permissions" '{"enabled":true}' 2>/dev/null); then
    echo "AVERTISSEMENT : options token-exchange et admin-fine-grained-authz:v1 absentes de ce Keycloak."
    echo "  Clients et rôles en place (connexion par mot de passe) ; connexion par code OTP indisponible."
    echo "  Ajouter --features=token-exchange,admin-fine-grained-authz:v1 au lancement de Keycloak, puis relancer."
    exit 0
fi
IMPERSONATION=$(echo "$REPONSE" | jq -r '.scopePermissions.impersonate')
ECHANGE=$(appel PUT "/clients/$BACKEND/management/permissions" '{"enabled":true}' | jq -r '.scopePermissions["token-exchange"]')
POLITIQUE=$(appel GET "$AUTHZ/policy?name=client-$ADMIN_CLIENT&exact=true" | jq -r '.[0].id // empty')
[ -n "$POLITIQUE" ] || POLITIQUE=$(appel POST "$AUTHZ/policy/client" \
    "{\"name\":\"client-$ADMIN_CLIENT\",\"logic\":\"POSITIVE\",\"clients\":[\"$ADMIN\"]}" | jq -r .id)

ajouter_politique() { # identifiant de permission
    permission=$(appel GET "$AUTHZ/permission/scope/$1")
    ressources=$(appel GET "$AUTHZ/policy/$1/resources" | jq '[.[]._id]')
    portees=$(appel GET "$AUTHZ/policy/$1/scopes" | jq '[.[].id]')
    politiques=$(appel GET "$AUTHZ/policy/$1/associatedPolicies" | jq --arg p "$POLITIQUE" '[.[].id] + [$p] | unique')
    # AFFIRMATIVE : chaque compte de service autorisé (VTC Manager, Partenaire) suffit.
    corps=$(echo "$permission" | jq --argjson r "$ressources" --argjson s "$portees" --argjson p "$politiques" \
        '{id, name, type, logic, decisionStrategy: "AFFIRMATIVE", resources: $r, scopes: $s, policies: $p}')
    appel PUT "$AUTHZ/permission/scope/$1" "$corps" >/dev/null
}
ajouter_politique "$IMPERSONATION"
ajouter_politique "$ECHANGE"
echo "Échange de jetons autorisé : $ADMIN_CLIENT → $CLIENT (impersonation), politiques existantes conservées"
