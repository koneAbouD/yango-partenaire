#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# construire_aab.sh — Construit l'Android App Bundle signé à envoyer sur
#                     Google Play (ADR 0035).
#
# Usage :
#   API_URL=https://<domaine>/api/v1 ./construire_aab.sh
#   API_URL=… ./construire_aab.sh --sans-tests      # saute analyze et test
#
# Prérequis : android/key.properties (modèle : android/key.properties.example).
# Avant chaque envoi : augmenter le +N de `version:` dans pubspec.yaml.
# Résultat : build/app/outputs/bundle/release/app-release.aab, et les symboles
# de débogage dans build/symboles/<version> (à conserver par version).
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail
cd "$(dirname "$0")"

if [[ -z "${API_URL:-}" ]]; then
  echo "❌  API_URL manquant : API_URL=https://<domaine>/api/v1 ./construire_aab.sh" >&2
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
echo "📦  Partenaire TMK $VERSION → $API_URL"

if [[ "${1:-}" != "--sans-tests" ]]; then
  flutter analyze
  flutter test
fi

SYMBOLES="build/symboles/$VERSION"
flutter build appbundle --release \
  --dart-define=API_URL="$API_URL" \
  --obfuscate --split-debug-info="$SYMBOLES"

AAB=build/app/outputs/bundle/release/app-release.aab
echo ""
echo "✅  $AAB"
echo "    Symboles : $SYMBOLES (à conserver pour lire les plantages de cette version)"
echo "    Envoi : Play Console → Tests → Test interne → Créer une version."
