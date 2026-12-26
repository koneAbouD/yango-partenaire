#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# construire_aab.sh — Construit l'Android App Bundle signé à envoyer sur
#                     Google Play (ADR 0035).
#
# Usage :
#   API_URL=https://<domaine>/api/v1 ./construire_aab.sh chauffeur
#   API_URL=… ./construire_aab.sh prospecteur --sans-tests   # saute analyze et test
#
# Prérequis : android/key.properties (modèle : android/key.properties.example).
# Avant chaque envoi : augmenter le +N de `version:` dans pubspec.yaml.
# Résultat : build/app/outputs/bundle/<public>Release/app-<public>-release.aab, et
# les symboles de débogage dans build/symboles/<version>-<public> (à conserver).
# Un public = une application Google Play (ADR 0039).
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail
cd "$(dirname "$0")"

PUBLIC="${1:-}"
if [[ "$PUBLIC" != chauffeur && "$PUBLIC" != prospecteur ]]; then
  echo "❌  Public à préciser : API_URL=… ./construire_aab.sh chauffeur|prospecteur" >&2
  exit 1
fi
if [[ -z "${API_URL:-}" ]]; then
  echo "❌  API_URL manquant : API_URL=https://<domaine>/api/v1 ./construire_aab.sh $PUBLIC" >&2
  exit 1
fi
if [[ "$API_URL" != https://* ]]; then
  echo "❌  API_URL doit être en https (usesCleartextTraffic=false) : $API_URL" >&2
  exit 1
fi
if [[ ! -f android/key.properties ]]; then
  echo "❌  android/key.properties absent : Google Play refuserait un AAB signé avec la clé debug." >&2
  echo "    Voir android/key.properties.example." >&2
  exit 1
fi
FICHIER_CLE=$(grep -E '^storeFile=' android/key.properties | cut -d= -f2-)
if [[ "$FICHIER_CLE" != /* ]]; then FICHIER_CLE="android/$FICHIER_CLE"; fi
if [[ ! -f "$FICHIER_CLE" ]]; then
  echo "❌  Keystore introuvable : $FICHIER_CLE" >&2
  exit 1
fi

VERSION=$(grep -E '^version:' pubspec.yaml | awk '{print $2}')
echo "📦  $PUBLIC $VERSION → $API_URL"

if [[ "${2:-}" != "--sans-tests" ]]; then
  flutter analyze
  flutter test
fi

SYMBOLES="build/symboles/$VERSION-$PUBLIC"
flutter build appbundle --release --flavor "$PUBLIC" -t "lib/main_$PUBLIC.dart" \
  --dart-define=API_URL="$API_URL" \
  --obfuscate --split-debug-info="$SYMBOLES"

AAB="build/app/outputs/bundle/${PUBLIC}Release/app-$PUBLIC-release.aab"
echo ""
echo "✅  $AAB"
echo "    Symboles : $SYMBOLES (à conserver pour lire les plantages de cette version)"
echo "    Envoi : Play Console → Tests → Test interne → Créer une version."
