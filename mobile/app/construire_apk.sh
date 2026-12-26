#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# construire_apk.sh — Construit les APK légers à distribuer directement
#                     (WhatsApp, lien), un par public (ADR 0039).
#
# Usage :
#   API_URL=https://<domaine>/api/v1 ./construire_apk.sh               # les deux
#   API_URL=… ./construire_apk.sh chauffeur                            # un seul
#
# Résultat, dans build/apk/<version>/ :
#   <application>-<version>-arm64.apk    téléphones récents (64 bits)
#   <application>-<version>-arm32.apk    téléphones anciens ou d'entrée de gamme
# Symboles de débogage dans build/symboles/<version>-<public>-apk (à conserver).
#
# Google Play : construire_aab.sh (Google choisit lui-même le bon processeur).
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail
cd "$(dirname "$0")"

if [[ "${API_URL:-}" != https://* ]]; then
  echo "❌  API_URL en https obligatoire : API_URL=https://<domaine>/api/v1 ./construire_apk.sh" >&2
  exit 1
fi
PUBLICS=("$@")
if [[ ${#PUBLICS[@]} -eq 0 ]]; then PUBLICS=(chauffeur prospecteur); fi
for PUBLIC in "${PUBLICS[@]}"; do
  if [[ "$PUBLIC" != chauffeur && "$PUBLIC" != prospecteur ]]; then
    echo "❌  Public inconnu : $PUBLIC (chauffeur ou prospecteur)" >&2
    exit 1
  fi
done
if [[ ! -f android/key.properties ]]; then
  echo "⚠️   android/key.properties absent : APK signés avec la clé debug de ce Mac."
fi

VERSION=$(grep -E '^version:' pubspec.yaml | awk '{print $2}')
DESTINATION="build/apk/$VERSION"
mkdir -p "$DESTINATION"

for PUBLIC in "${PUBLICS[@]}"; do
  echo "📦  $PUBLIC $VERSION → $API_URL"
  flutter build apk --release --flavor "$PUBLIC" -t "lib/main_$PUBLIC.dart" \
    --target-platform android-arm,android-arm64 --split-per-abi \
    -P apkCompact=true \
    --dart-define=API_URL="$API_URL" \
    --obfuscate --split-debug-info="build/symboles/$VERSION-$PUBLIC-apk"
  SORTIE=build/app/outputs/flutter-apk
  cp "$SORTIE/app-arm64-v8a-$PUBLIC-release.apk" "$DESTINATION/tmk-$PUBLIC-$VERSION-arm64.apk"
  cp "$SORTIE/app-armeabi-v7a-$PUBLIC-release.apk" "$DESTINATION/tmk-$PUBLIC-$VERSION-arm32.apk"
done

echo ""
echo "✅  $DESTINATION"
ls -lh "$DESTINATION" | awk 'NR > 1 {print "    " $5 "  " $9}'
