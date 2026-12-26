#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# run_device.sh — Lance l'application mobile sur un vrai téléphone, branchée
#                 sur le backend de développement du Mac (port 8084), comme
#                 le script de VTC Manager.
#
#   Android : tunnel `adb reverse` → DEV_HOST=localhost (rien à exposer).
#   iPhone  : IP du Mac sur le Wi-Fi → DEV_HOST=<ip>. Le backend lancé depuis
#             l'IDE (ou `mvn spring-boot:run`) écoute déjà sur le réseau.
#
# Usage :
#   ./run_device.sh                  # application chauffeur, debug par défaut
#   PUBLIC=prospecteur ./run_device.sh   # application prospecteur (Android et iPhone)
#   ./run_device.sh --release        # flags flutter supplémentaires
#   PORT=8090 ./run_device.sh        # autre port backend
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail
cd "$(dirname "$0")"

PORT="${PORT:-8084}"
PUBLIC="${PUBLIC:-chauffeur}"

# ── 1. Appareil physique (exclut web, macOS, simulateurs et émulateurs) ──────
echo "🔍  Recherche d'un appareil connecté..."
# Ligne : "  Nom (mobile) • DEVICE_ID • ios • iOS x.x" ou "• android-arm64 •".
LIGNE=$(flutter devices --device-timeout 5 2>/dev/null \
  | grep -E "•[[:space:]]+(ios|android[-a-z0-9]*)[[:space:]]+•" \
  | grep -iv "simulator\|emulator" \
  | head -1 || true)

if [[ -z "$LIGNE" ]]; then
  echo ""
  echo "⚠️   Aucun appareil physique détecté : branchez et déverrouillez le téléphone"
  echo "    (mode développeur activé), puis relancez."
  echo ""
  flutter devices
  exit 1
fi

DEVICE_ID=$(echo "$LIGNE" | awk -F'•' '{gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2); print $2}')
PLATEFORME=$(echo "$LIGNE" | awk -F'•' '{gsub(/^[[:space:]]+|[[:space:]]+$/, "", $3); print $3}')
echo "📱  Appareil : $DEVICE_ID ($PLATEFORME)"

# ── 2. Hôte du backend vu du téléphone ───────────────────────────────────────
HOTE=""
if [[ "$PLATEFORME" == android* ]] && adb -s "$DEVICE_ID" reverse tcp:"$PORT" tcp:"$PORT" >/dev/null 2>&1; then
  HOTE="localhost"
  echo "🔌  Tunnel adb reverse actif : localhost:$PORT du téléphone → Mac:$PORT"
else
  for iface in en0 en1 en2; do
    HOTE=$(ipconfig getifaddr "$iface" 2>/dev/null || true)
    [[ -n "$HOTE" ]] && break
  done
  if [[ -z "$HOTE" ]]; then
    echo ""
    echo "❌  IP locale non détectée. Connectez le Mac au Wi-Fi du téléphone, ou lancez :"
    echo "    flutter run -d $DEVICE_ID --flavor $PUBLIC -t lib/main_$PUBLIC.dart --dart-define=DEV_HOST=<ip-du-mac>"
    exit 1
  fi
  echo "🌐  IP du Mac : $HOTE (téléphone et Mac sur le même réseau)"
  if ! nc -z -G 2 "$HOTE" "$PORT" >/dev/null 2>&1; then
    echo "⚠️   Backend injoignable sur $HOTE:$PORT : le démarrer depuis l'IDE (ou mvn spring-boot:run)."
  fi
fi

echo "🚀  API : http://$HOTE:$PORT/api/v1"
echo ""
# Les variantes (`--flavor`) n'existent que sur Android (ADR 0039).
VARIANTE=()
if [[ "$PLATEFORME" == android* ]]; then VARIANTE=(--flavor "$PUBLIC"); fi
flutter run -d "$DEVICE_ID" ${VARIANTE[@]+"${VARIANTE[@]}"} -t "lib/main_$PUBLIC.dart" --dart-define=DEV_HOST="$HOTE" "$@"
