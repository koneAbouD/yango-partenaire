#!/bin/sh
# Realm Keycloak propre à Yango Partenaire, dans le Keycloak de l'infrastructure commune. Rejouable : ne crée que
# ce qui manque, puis aligne les réglages et les secrets. Voir README.md de ce dossier.
#
#   ./creer-realm.sh                    # realm « partenaire » sur http://localhost:8080
#   REALM=autre KC_URL=http://… ./creer-realm.sh
#   SSL_REQUIS=external KC_URL=https://… ./creer-realm.sh   # HTTPS exigé, si Keycloak lit les en-têtes du proxy
#
# Étapes :
#   1. realm (connexion seulement par le backend : ni inscription, ni mot de passe oublié ; mot de passe de
#      10 caractères au moins, différent de l'identifiant, comme l'annonce le backend) ;
#   2. profil utilisateur : attribut « telephone » (lu par le backend, modifiable par l'administration seulement) ;
#   3. clients, rôles, claim telephone, compte de service et échange de jetons : configurer.sh ;
#   4. compte de test « gestionnaire.test » (rôle ADMIN) si TEST_GESTIONNAIRE_PASSWORD est renseigné.
#
# Valeurs lues, sauf si la variable est déjà définie dans l'environnement :
#   ../../.env (infrastructure) : KEYCLOAK_ADMIN, KEYCLOAK_ADMIN_PASSWORD (compte d'administration de Keycloak) ;
#   ../.env    (Partenaire)     : KEYCLOAK_CLIENT_SECRET, KEYCLOAK_ADMIN_CLIENT_SECRET, TEST_GESTIONNAIRE_PASSWORD.
# Outils : curl et jq.
set -eu

DIR=$(cd "$(dirname "$0")" && pwd)
INFRA_ENV=${INFRA_ENV:-$DIR/../../.env}
PARTENAIRE_ENV=${PARTENAIRE_ENV:-$DIR/../.env}

# Valeur d'une clé dans un fichier .env (sans l'exécuter : certaines valeurs contiennent des espaces).
lire() { # fichier clé
    [ -f "$1" ] && grep -E "^$2=" "$1" | tail -1 | cut -d= -f2- || true
}

KC_URL=${KC_URL:-http://localhost:8080}
REALM=${REALM:-partenaire}
# none en local (Keycloak en HTTP, appelé par le port publié de Docker), comme vtc-manager.
# Sur le VPS aussi : Nginx termine le HTTPS sans que Keycloak le sache (external : « HTTPS required »).
SSL_REQUIS=${SSL_REQUIS:-none}
KC_ADMIN=${KC_ADMIN:-$(lire "$INFRA_ENV" KEYCLOAK_ADMIN)}
KC_ADMIN_PASSWORD=${KC_ADMIN_PASSWORD:-$(lire "$INFRA_ENV" KEYCLOAK_ADMIN_PASSWORD)}
KEYCLOAK_CLIENT_SECRET=${KEYCLOAK_CLIENT_SECRET:-$(lire "$PARTENAIRE_ENV" KEYCLOAK_CLIENT_SECRET)}
KEYCLOAK_ADMIN_CLIENT_SECRET=${KEYCLOAK_ADMIN_CLIENT_SECRET:-$(lire "$PARTENAIRE_ENV" KEYCLOAK_ADMIN_CLIENT_SECRET)}
TEST_GESTIONNAIRE_PASSWORD=${TEST_GESTIONNAIRE_PASSWORD:-$(lire "$PARTENAIRE_ENV" TEST_GESTIONNAIRE_PASSWORD)}
CLIENT=${KEYCLOAK_CLIENT_ID:-partenaire-backend}
: "${KC_ADMIN:?absent de $INFRA_ENV (KEYCLOAK_ADMIN)}" "${KC_ADMIN_PASSWORD:?absent de $INFRA_ENV (KEYCLOAK_ADMIN_PASSWORD)}"
: "${KEYCLOAK_CLIENT_SECRET:?absent de $PARTENAIRE_ENV}" "${KEYCLOAK_ADMIN_CLIENT_SECRET:?absent de $PARTENAIRE_ENV}"
# Sur le VPS, le script tourne dans un conteneur Alpine nu (deploiement/bascule-realm/README.md).
if ! command -v jq >/dev/null 2>&1; then
    if command -v apk >/dev/null 2>&1; then apk add --no-cache curl jq >/dev/null
    else echo "jq est requis (brew install jq)"; exit 1; fi
fi

echo "Attente de Keycloak sur $KC_URL…"
until curl -sf "$KC_URL/realms/master" >/dev/null; do sleep 3; done

jeton() {
    curl -sf -d client_id=admin-cli -d grant_type=password \
        --data-urlencode "username=$KC_ADMIN" --data-urlencode "password=$KC_ADMIN_PASSWORD" \
        "$KC_URL/realms/master/protocol/openid-connect/token" | jq -r .access_token
}
JETON=$(jeton) || { echo "Connexion administrateur refusée ($KC_ADMIN) : vérifier $INFRA_ENV"; exit 1; }
appel() { # méthode chemin [corps] — chemin relatif à /admin/realms
    if [ $# -ge 3 ]; then
        curl -sf -X "$1" -H "Authorization: Bearer $JETON" -H 'Content-Type: application/json' "$KC_URL/admin/realms$2" -d "$3"
    else
        curl -sf -X "$1" -H "Authorization: Bearer $JETON" "$KC_URL/admin/realms$2"
    fi
}

# 1. Realm
REGLAGES=$(jq -n --arg r "$REALM" --arg ssl "$SSL_REQUIS" '{
    realm: $r, displayName: "Yango Partenaire", enabled: true, sslRequired: $ssl,
    registrationAllowed: false, resetPasswordAllowed: false, rememberMe: false,
    loginWithEmailAllowed: true, duplicateEmailsAllowed: false, editUsernameAllowed: false,
    bruteForceProtected: true, internationalizationEnabled: true,
    passwordPolicy: "length(10) and notUsername(undefined)",
    supportedLocales: ["fr"], defaultLocale: "fr"}')
if appel GET "/$REALM" >/dev/null 2>&1; then
    appel PUT "/$REALM" "$REGLAGES" >/dev/null
    echo "Realm $REALM existant : réglages alignés"
else
    appel POST "" "$REGLAGES" >/dev/null
    echo "Realm $REALM créé"
fi

# 2. Profil utilisateur : attribut telephone (format 225XXXXXXXXXX, écrit par le backend)
PROFIL=$(appel GET "/$REALM/users/profile")
if [ -z "$(echo "$PROFIL" | jq -r '.attributes[] | select(.name == "telephone") | .name')" ]; then
    PROFIL=$(echo "$PROFIL" | jq '.attributes += [{
        name: "telephone", displayName: "Téléphone", multivalued: false,
        permissions: {view: ["admin", "user"], edit: ["admin"]},
        validations: {pattern: {pattern: "^225[0-9]{10}$", "error-message": "Format attendu : 225XXXXXXXXXX"}}}]')
    appel PUT "/$REALM/users/profile" "$PROFIL" >/dev/null
    echo "Attribut telephone ajouté au profil utilisateur"
fi

# 3. Clients, rôles, claim, compte de service, échange de jetons
KC_URL="$KC_URL" REALM="$REALM" KC_ADMIN="$KC_ADMIN" KC_ADMIN_PASSWORD="$KC_ADMIN_PASSWORD" \
KEYCLOAK_CLIENT_SECRET="$KEYCLOAK_CLIENT_SECRET" KEYCLOAK_ADMIN_CLIENT_SECRET="$KEYCLOAK_ADMIN_CLIENT_SECRET" \
    sh "$DIR/configurer.sh"

# 4. Compte de test local
if [ -n "$TEST_GESTIONNAIRE_PASSWORD" ]; then
    JETON=$(jeton)
    UTILISATEUR=gestionnaire.test
    ID=$(appel GET "/$REALM/users?username=$UTILISATEUR&exact=true" | jq -r '.[0].id // empty')
    if [ -z "$ID" ]; then
        appel POST "/$REALM/users" "{\"username\":\"$UTILISATEUR\",\"enabled\":true,\"emailVerified\":true,
            \"email\":\"$UTILISATEUR@partenaire.local\",\"firstName\":\"Gestionnaire\",\"lastName\":\"Test\"}" >/dev/null
        ID=$(appel GET "/$REALM/users?username=$UTILISATEUR&exact=true" | jq -r '.[0].id')
    fi
    appel PUT "/$REALM/users/$ID/reset-password" \
        "$(jq -n --arg p "$TEST_GESTIONNAIRE_PASSWORD" '{type: "password", value: $p, temporary: false}')" >/dev/null
    BACKEND=$(appel GET "/$REALM/clients?clientId=$CLIENT" | jq -r '.[0].id')
    ROLE=$(appel GET "/$REALM/clients/$BACKEND/roles/ADMIN")
    appel POST "/$REALM/users/$ID/role-mappings/clients/$BACKEND" "[$ROLE]" >/dev/null
    echo "Compte de test $UTILISATEUR (rôle ADMIN de $CLIENT) en place"
fi

echo "Realm $REALM prêt : $KC_URL/realms/$REALM"
echo "Pour l'utiliser : KEYCLOAK_REALM=$REALM dans $(cd "$(dirname "$PARTENAIRE_ENV")" && pwd)/$(basename "$PARTENAIRE_ENV"), puis redémarrer le backend."
