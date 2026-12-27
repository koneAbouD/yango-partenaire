#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# creer_cle.sh — Crée, une seule fois, la clé de signature des applications
#                Android (ADR 0035) et la déclare dans android/key.properties.
#
# Usage : ./creer_cle.sh      (demande le mot de passe, sans l'afficher)
#
# Résultat : ~/cles/partenaire-upload.jks et android/key.properties, tous deux
# hors Git et lisibles par vous seul. À sauvegarder aussitôt avec le mot de
# passe : sans eux, plus aucune mise à jour des APK distribués directement.
# Ne remplace jamais une clé ou un key.properties existant.
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail
cd "$(dirname "$0")"
umask 077

CLE="$HOME/cles/partenaire-upload.jks"
PROPRIETES="android/key.properties"
for FICHIER in "$CLE" "$PROPRIETES"; do
  if [[ -e "$FICHIER" ]]; then
    echo "❌  $FICHIER existe déjà : rien n'a été modifié." >&2
    exit 1
  fi
done

JAVA=$(/usr/libexec/java_home -v 21)
echo "Mot de passe de la clé : 12 caractères au moins, sans espace, accent ni barre oblique inverse (\\)."
read -r -s -p "Mot de passe : " MOT_DE_PASSE; echo
read -r -s -p "Encore une fois : " CONFIRMATION; echo
if [[ "$MOT_DE_PASSE" != "$CONFIRMATION" ]]; then
  echo "❌  Les deux saisies diffèrent : rien n'a été créé." >&2
  exit 1
fi
if [[ ${#MOT_DE_PASSE} -lt 12 ]] || printf '%s' "$MOT_DE_PASSE" | LC_ALL=C grep -q '[^!-~]\|\\'; then
  echo "❌  Mot de passe refusé (longueur ou caractères) : rien n'a été créé." >&2
  exit 1
fi

mkdir -p "$(dirname "$CLE")"
# Par l'environnement, pour ne pas apparaître dans la liste des processus.
MOT_DE_PASSE="$MOT_DE_PASSE" "$JAVA/bin/keytool" -genkeypair -keystore "$CLE" -storetype PKCS12 \
  -storepass:env MOT_DE_PASSE -keypass:env MOT_DE_PASSE \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Partenaire TMK, O=TMK, C=CI"
printf 'storeFile=%s\nstorePassword=%s\nkeyAlias=upload\nkeyPassword=%s\n' \
  "$CLE" "$MOT_DE_PASSE" "$MOT_DE_PASSE" > "$PROPRIETES"

echo ""
echo "✅  Clé créée : $CLE"
MOT_DE_PASSE="$MOT_DE_PASSE" "$JAVA/bin/keytool" -J-Duser.language=en -list -v -keystore "$CLE" -storepass:env MOT_DE_PASSE \
  | grep 'SHA256:' | sed 's/^[[:space:]]*/    /'
echo "    À faire maintenant : copier ce fichier et son mot de passe en lieu sûr, hors de ce Mac."
